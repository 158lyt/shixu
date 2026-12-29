package com.shixu.user.service;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.ErrorCode;
import com.shixu.common.PasswordUtil;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.UserBrief;
import com.shixu.user.dto.AuthResponse;
import com.shixu.user.dto.LoginRequest;
import com.shixu.user.dto.RealNameRequest;
import com.shixu.user.dto.RegisterRequest;
import com.shixu.user.dto.UpdateProfileRequest;
import com.shixu.user.dto.UserVO;
import com.shixu.user.entity.LoginLog;
import com.shixu.user.entity.Privacy;
import com.shixu.user.entity.User;
import com.shixu.user.repository.LoginLogRepository;
import com.shixu.user.repository.UserRepository;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class UserService {

    private static final Pattern PHONE_PATTERN = Pattern.compile("^1\\d{10}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    /** 邮箱登录失败且系统里查不到手机号时，login_log.phone 写占位（校验器要求 ^1\d{10}$） */
    private static final String PLACEHOLDER_PHONE = "10000000000";

    private final UserRepository userRepository;
    private final LoginLogRepository loginLogRepository;
    private final MongoTemplate mongo;
    private final StringRedisTemplate redis;

    @Value("${shixu.token-ttl-hours:72}")
    private long tokenTtlHours;

    public UserService(UserRepository userRepository, LoginLogRepository loginLogRepository,
                       MongoTemplate mongo, StringRedisTemplate redis) {
        this.userRepository = userRepository;
        this.loginLogRepository = loginLogRepository;
        this.mongo = mongo;
        this.redis = redis;
    }

    // ------------------------------------------------------------ 注册 / 登录 / 退出

    public AuthResponse register(RegisterRequest req) {
        String phone = req.getPhone() == null ? null : req.getPhone().trim();
        String nickname = req.getNickname() == null ? null : req.getNickname().trim();
        if (nickname == null || nickname.length() < 2 || nickname.length() > 20) {
            throw BizException.badRequest("昵称长度需为 2–20 个字符");
        }
        String email = normalizeEmail(req.getEmail());
        if (email != null) {
            if (email.length() > 100 || !EMAIL_PATTERN.matcher(email).matches()) {
                throw BizException.badRequest("邮箱格式不正确");
            }
            if (userRepository.existsByEmail(email)) {
                throw BizException.conflict("该邮箱已被使用");
            }
        }
        String campus = req.getCampus();
        if (campus == null || campus.isBlank()) {
            campus = "HANGKONG";
        } else if (!Constants.isValidCampus(campus)) {
            throw BizException.badRequest("校区只能是航空港校区（HANGKONG）或龙泉校区（LONGQUAN）");
        }
        if (phone != null && userRepository.existsByPhone(phone)) {
            throw BizException.conflict("该手机号已注册");
        }

        LocalDateTime now = DateTimeUtil.now();
        User u = new User();
        u.setPhone(phone);
        u.setSalt(PasswordUtil.randomSalt());
        u.setPasswordHash(PasswordUtil.hash(u.getSalt(), req.getPassword()));
        u.setNickname(nickname);
        u.setEmail(email);
        u.setWechatOpenId(null);
        u.setBio("");
        u.setAvatar("");
        u.setSchool(Constants.SCHOOL);
        u.setCampus(campus);
        u.setBuilding("");
        u.setCollege("");
        u.setStudentNo(null);
        u.setRealName("");
        u.setRealNameStatus(Constants.REALNAME_NONE);
        u.setRealNameRejectReason("");
        u.setContact("");
        u.setPrivacy(Privacy.defaults());
        u.setRole(Constants.ROLE_STUDENT);
        u.setCreditScore(100);
        u.setStatus(Constants.USER_NORMAL);
        u.setCreatedAt(now);
        u.setLastLoginAt(null);
        u.setUpdatedAt(now);
        try {
            userRepository.save(u);
        } catch (DuplicateKeyException e) {
            // 并发下唯一索引兜底：再区分是手机号还是邮箱冲突
            if (phone != null && userRepository.existsByPhone(phone)) {
                throw BizException.conflict("该手机号已注册");
            }
            if (email != null && userRepository.existsByEmail(email)) {
                throw BizException.conflict("该邮箱已被使用");
            }
            throw BizException.conflict("手机号或邮箱已被注册");
        }
        String token = createSession(u.getId());
        return new AuthResponse(token, toVO(u));
    }

    public AuthResponse login(LoginRequest req, String ip, String userAgent) {
        String account = firstNonBlank(req.getAccount(), req.getPhone(), req.getEmail());
        if (account == null) {
            throw BizException.badRequest("请输入手机号或邮箱");
        }
        account = account.trim();
        boolean phoneLike = PHONE_PATTERN.matcher(account).matches();
        User user = phoneLike
                ? userRepository.findByPhone(account).orElse(null)
                : userRepository.findByEmail(account).orElse(null);
        if (user == null) {
            writeLoginLog(null, phoneLike ? account : PLACEHOLDER_PHONE, false, "LOGIN_FAILED", ip, userAgent);
            throw BizException.unauthorized("手机号/邮箱或密码错误");
        }
        if (!PasswordUtil.hash(user.getSalt(), req.getPassword()).equals(user.getPasswordHash())) {
            writeLoginLog(user.getId(), user.getPhone(), false, "LOGIN_FAILED", ip, userAgent);
            throw BizException.unauthorized("手机号/邮箱或密码错误");
        }
        if (Constants.USER_BANNED.equals(user.getStatus())) {
            writeLoginLog(user.getId(), user.getPhone(), false, "BANNED", ip, userAgent);
            String reason = user.getStatusReason();
            String msg = (reason == null || reason.isBlank()) ? "账号已被封禁，请联系管理员" : "账号已被封禁：" + reason;
            throw new BizException(ErrorCode.FORBIDDEN, msg);
        }
        user.setLastLoginAt(DateTimeUtil.now());
        userRepository.save(user);
        writeLoginLog(user.getId(), user.getPhone(), true, null, ip, userAgent);
        String token = createSession(user.getId());
        return new AuthResponse(token, toVO(user));
    }

    public void logout(String token) {
        if (token != null) {
            redis.delete(AuthInterceptor.TOKEN_PREFIX + token);
        }
    }

    // ------------------------------------------------------------ 个人资料 / 实名

    public UserVO me(CurrentUser cu) {
        return toVO(requireUser(cu.getId()));
    }

    public UserVO updateProfile(CurrentUser cu, UpdateProfileRequest req) {
        User user = requireUser(cu.getId());
        if (req.getNickname() != null) {
            String n = req.getNickname().trim();
            if (n.length() < 2 || n.length() > 20) {
                throw BizException.badRequest("昵称长度需为 2–20 个字符");
            }
            user.setNickname(n);
        }
        if (req.getBio() != null) {
            user.setBio(req.getBio().trim());
        }
        if (req.getAvatar() != null) {
            user.setAvatar(req.getAvatar().trim());
        }
        if (req.getBuilding() != null) {
            user.setBuilding(req.getBuilding().trim());
        }
        if (req.getContact() != null) {
            user.setContact(req.getContact().trim());
        }
        if (req.getEmail() != null) {
            String email = req.getEmail().trim();
            if (email.isEmpty()) {
                user.setEmail(null);
            } else {
                if (email.length() > 100 || !EMAIL_PATTERN.matcher(email).matches()) {
                    throw BizException.badRequest("邮箱格式不正确");
                }
                if (!email.equals(user.getEmail())) {
                    boolean used = mongo.exists(
                            Query.query(Criteria.where("email").is(email).and("_id").ne(user.getId())), "user");
                    if (used) {
                        throw BizException.conflict("该邮箱已被使用");
                    }
                    user.setEmail(email);
                }
            }
        }
        if (req.getCampus() != null) {
            if (!Constants.isValidCampus(req.getCampus())) {
                throw BizException.badRequest("校区只能是航空港校区（HANGKONG）或龙泉校区（LONGQUAN）");
            }
            user.setCampus(req.getCampus());
        }
        if (req.getPrivacy() != null) {
            Privacy p = user.getPrivacy() == null ? Privacy.defaults() : user.getPrivacy();
            if (req.getPrivacy().getShowBuilding() != null) {
                p.setShowBuilding(req.getPrivacy().getShowBuilding());
            }
            if (req.getPrivacy().getShowContact() != null) {
                p.setShowContact(req.getPrivacy().getShowContact());
            }
            user.setPrivacy(p);
        }
        user.setUpdatedAt(DateTimeUtil.now());
        try {
            userRepository.save(user);
        } catch (DuplicateKeyException e) {
            throw BizException.conflict("该邮箱已被使用");
        }
        return toVO(user);
    }

    public UserVO submitRealName(CurrentUser cu, RealNameRequest req) {
        User user = requireUser(cu.getId());
        if (Constants.REALNAME_PENDING.equals(user.getRealNameStatus())) {
            throw BizException.conflict("实名认证正在审核中，请耐心等待");
        }
        if (Constants.REALNAME_APPROVED.equals(user.getRealNameStatus())) {
            throw BizException.conflict("已完成实名认证，无需重复提交");
        }
        if (!Constants.isValidCampus(req.getCampus())) {
            throw BizException.badRequest("请选择正确的校区");
        }
        String studentNo = req.getStudentNo().trim();
        String realName = req.getRealName().trim();
        String college = req.getCollege().trim();
        String building = req.getBuilding().trim();
        if (studentNo.isEmpty() || studentNo.length() > 20) {
            throw BizException.badRequest("学号格式不正确");
        }
        if (realName.isEmpty() || realName.length() > 20) {
            throw BizException.badRequest("真实姓名不能超过 20 字");
        }
        if (college.isEmpty() || college.length() > 50) {
            throw BizException.badRequest("院系不能超过 50 字");
        }
        if (building.isEmpty() || building.length() > 50) {
            throw BizException.badRequest("楼栋不能超过 50 字");
        }
        boolean used = mongo.exists(
                Query.query(Criteria.where("studentNo").is(studentNo).and("_id").ne(user.getId())), "user");
        if (used) {
            throw BizException.conflict("该学号已被其他账号使用");
        }
        user.setStudentNo(studentNo);
        user.setRealName(realName);
        user.setCollege(college);
        user.setBuilding(building);
        user.setCampus(req.getCampus());
        if (req.getContact() != null) {
            user.setContact(req.getContact().trim());
        }
        user.setRealNameStatus(Constants.REALNAME_PENDING);
        user.setRealNameRejectReason("");
        user.setUpdatedAt(DateTimeUtil.now());
        try {
            userRepository.save(user);
        } catch (DuplicateKeyException e) {
            throw BizException.conflict("该学号已被其他账号使用");
        }
        return toVO(user);
    }

    // ------------------------------------------------------------ 内部接口（Feign）

    public UserBrief getBrief(String id) {
        return toBrief(requireUser(id));
    }

    public List<UserBrief> batch(List<String> ids) {
        Set<ObjectId> oids = new LinkedHashSet<>();
        if (ids != null) {
            for (String s : ids) {
                if (s != null && ObjectId.isValid(s.trim())) {
                    oids.add(new ObjectId(s.trim()));
                }
            }
        }
        List<UserBrief> list = new ArrayList<>();
        if (oids.isEmpty()) {
            return list;
        }
        for (User u : userRepository.findAllById(oids)) {
            list.add(toBrief(u));
        }
        return list;
    }

    /** 调整信用分：新分数截断在 0–150 */
    public UserBrief addCredit(String id, int delta) {
        User u = requireUser(id);
        int score = u.getCreditScore() == null ? 100 : u.getCreditScore();
        int next = Math.max(0, Math.min(150, score + delta));
        u.setCreditScore(next);
        u.setUpdatedAt(DateTimeUtil.now());
        userRepository.save(u);
        return toBrief(u);
    }

    public void changeRole(String id, String role) {
        if (!Constants.ROLE_STUDENT.equals(role) && !Constants.ROLE_MERCHANT.equals(role)
                && !Constants.ROLE_ADMIN.equals(role)) {
            throw BizException.badRequest("角色只能是 STUDENT / MERCHANT / ADMIN");
        }
        User u = requireUser(id);
        u.setRole(role);
        u.setUpdatedAt(DateTimeUtil.now());
        userRepository.save(u);
    }

    // ------------------------------------------------------------ 工具方法

    private User requireUser(String id) {
        if (!ObjectId.isValid(id)) {
            throw BizException.notFound("用户不存在");
        }
        return userRepository.findById(new ObjectId(id)).orElseThrow(() -> BizException.notFound("用户不存在"));
    }

    private UserVO toVO(User u) {
        return UserVO.from(u, resolveMerchantStatus(u.getId()));
    }

    /** merchantStatus 由服务商记录派生：没有记录为 NONE，否则取店铺 status */
    private String resolveMerchantStatus(ObjectId userId) {
        Document doc = mongo.findOne(Query.query(Criteria.where("userId").is(userId)), Document.class, "merchant");
        if (doc == null) {
            return Constants.MERCHANT_NONE;
        }
        String s = doc.getString("status");
        return s == null ? Constants.MERCHANT_NONE : s;
    }

    private UserBrief toBrief(User u) {
        UserBrief b = new UserBrief();
        b.setId(u.getId() == null ? null : u.getId().toHexString());
        b.setNickname(u.getNickname());
        b.setAvatar(u.getAvatar());
        b.setCreditScore(u.getCreditScore());
        b.setCampus(u.getCampus());
        b.setSchool(u.getSchool());
        b.setRole(u.getRole());
        b.setRealNameStatus(u.getRealNameStatus());
        b.setStatus(u.getStatus());
        return b;
    }

    private String createSession(ObjectId userId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        redis.opsForValue().set(AuthInterceptor.TOKEN_PREFIX + token, userId.toHexString(),
                Duration.ofHours(tokenTtlHours));
        return token;
    }
//写入登录日志
    private void writeLoginLog(ObjectId userId, String phone, boolean success, String failReason,
                               String ip, String userAgent) {
        LoginLog log = new LoginLog();
        log.setUserId(userId);
        log.setPhone(phone);
        log.setSuccess(success);
        log.setFailReason(failReason);
        log.setIp(ip);
        log.setUserAgent(userAgent);
        log.setCreatedAt(DateTimeUtil.now());
        loginLogRepository.save(log);
    }

    private String normalizeEmail(String email) {
        if (email == null) {
            return null;
        }
        String e = email.trim();
        return e.isEmpty() ? null : e;
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }
}
