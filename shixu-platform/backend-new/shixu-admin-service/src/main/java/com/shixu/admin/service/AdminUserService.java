package com.shixu.admin.service;

import com.shixu.admin.dto.AdminRequests;
import com.shixu.admin.dto.AdminUserVO;
import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 管理端用户管理：用户列表（不脱敏，供实名审核弹窗核对）、实名审核、警告、限制 / 封禁 / 恢复。
 * 警告只写操作日志与通知，不改账号状态；不能处罚管理员本人（或管理员账号）。
 */
@Service
public class AdminUserService {

    private static final Set<String> ROLES = Set.of("STUDENT", "MERCHANT", "ADMIN");
    private static final Set<String> REALNAME_STATUSES = Set.of("NONE", "PENDING", "APPROVED", "REJECTED");
    private static final Set<String> USER_STATUSES = Set.of("NORMAL", "LIMITED", "BANNED");

    private final MongoTemplate mongo;
    private final OperLogService operLogService;
    private final NoticePusher noticePusher;

    public AdminUserService(MongoTemplate mongo, OperLogService operLogService, NoticePusher noticePusher) {
        this.mongo = mongo;
        this.operLogService = operLogService;
        this.noticePusher = noticePusher;
    }

    // ------------------------------------------------------------ 列表

    public PageResult<AdminUserVO> list(String keyword, String role, String realNameStatus, String status,
                                        Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        List<Criteria> ands = new ArrayList<>();
        if (hasText(keyword)) {
            String rx = Pattern.quote(keyword.trim());
            ands.add(new Criteria().orOperator(
                    Criteria.where("nickname").regex(rx, "i"),
                    Criteria.where("phone").regex(rx, "i"),
                    Criteria.where("email").regex(rx, "i"),
                    Criteria.where("studentNo").regex(rx, "i"),
                    Criteria.where("realName").regex(rx, "i")));
        }
        if (hasText(role)) {
            if (!ROLES.contains(role.trim())) {
                throw BizException.badRequest("角色不正确");
            }
            ands.add(Criteria.where("role").is(role.trim()));
        }
        if (hasText(realNameStatus)) {
            if (!REALNAME_STATUSES.contains(realNameStatus.trim())) {
                throw BizException.badRequest("实名状态不正确");
            }
            ands.add(Criteria.where("realNameStatus").is(realNameStatus.trim()));
        }
        if (hasText(status)) {
            if (!USER_STATUSES.contains(status.trim())) {
                throw BizException.badRequest("账号状态不正确");
            }
            ands.add(Criteria.where("status").is(status.trim()));
        }
        Criteria c = ands.isEmpty() ? new Criteria() : new Criteria().andOperator(ands.toArray(new Criteria[0]));
        long total = mongo.count(Query.query(c), Document.class, "user");
        List<Document> docs = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Document.class, "user");
        List<AdminUserVO> out = new ArrayList<>();
        for (Document d : docs) {
            out.add(toVO(d));
        }
        return PageResult.of(out, total, p, s);
    }

    /** 待办数量：{ auditGoods, verifyUsers, reports, merchantPending } */
    public Map<String, Object> todo() {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("auditGoods", mongo.count(Query.query(Criteria.where("status").is("PENDING")), "goods"));
        res.put("verifyUsers", mongo.count(Query.query(Criteria.where("realNameStatus").is("PENDING")), "user"));
        res.put("reports", mongo.count(Query.query(Criteria.where("status").is("PENDING")), "report"));
        res.put("merchantPending", mongo.count(Query.query(Criteria.where("status").is("PENDING")), "merchant"));
        return res;
    }

    // ------------------------------------------------------------ 实名审核

    public AdminUserVO verify(String userId, AdminRequests.VerifyRequest req, CurrentUser cu) {
        Document user = requireUserDoc(userId);
        String target = req == null || req.getVerifyStatus() == null ? null : req.getVerifyStatus().trim();
        if (!"APPROVED".equals(target) && !"REJECTED".equals(target)) {
            throw BizException.badRequest("审核结果只能是 APPROVED 或 REJECTED");
        }
        if (!"PENDING".equals(user.getString("realNameStatus"))) {
            throw BizException.conflict("只有待审核的实名申请可以审核");
        }
        String remark = req.getRemark() == null ? "" : req.getRemark().trim();
        if (remark.length() > 200) {
            throw BizException.badRequest("原因不能超过 200 字");
        }
        String reason = "REJECTED".equals(target) ? (remark.isEmpty() ? "实名信息未通过审核" : remark) : "";
        LocalDateTime now = DateTimeUtil.now();
        mongo.updateFirst(Query.query(Criteria.where("_id").is(user.getObjectId("_id"))),
                new Update().set("realNameStatus", target)
                        .set("realNameReviewedBy", new ObjectId(cu.getId()))
                        .set("realNameReviewedAt", now)
                        .set("realNameRejectReason", reason)
                        .set("updatedAt", now), "user");
        String nickname = user.getString("nickname");
        String realName = user.getString("realName");
        if ("APPROVED".equals(target)) {
            noticePusher.toUser(userId, "实名认证审核通过", "你的实名认证申请已通过审核，现在可以发布闲置、发起预约和评价了。", null, null);
            operLogService.log(cu, "AUDIT_REALNAME", "USER", userId,
                    "实名审核通过：" + nickname + "（" + safe(realName) + "）");
        } else {
            noticePusher.toUser(userId, "实名认证未通过", "你的实名认证申请未通过审核，原因：" + reason + "。请修改后重新提交。", null, null);
            operLogService.log(cu, "AUDIT_REALNAME", "USER", userId,
                    "实名审核驳回：" + nickname + "（" + safe(realName) + "），原因：" + reason);
        }
        Document fresh = mongo.findById(user.getObjectId("_id"), Document.class, "user");
        return toVO(fresh);
    }

    // ------------------------------------------------------------ 警告 / 账号状态

    public AdminUserVO warn(String userId, AdminRequests.WarnRequest req, CurrentUser cu) {
        Document user = requireUserDoc(userId);
        String remark = req == null || req.getRemark() == null ? "" : req.getRemark().trim();
        if (remark.isEmpty()) {
            throw BizException.badRequest("请填写警告说明");
        }
        if (remark.length() > 200) {
            throw BizException.badRequest("警告说明不能超过 200 字");
        }
        if (userId.equals(cu.getId())) {
            throw BizException.badRequest("不能警告管理员本人");
        }
        noticePusher.toUser(userId, "违规警告", "管理员向你发出警告：" + remark + "。请遵守平台规则，避免再次违规。", null, null);
        operLogService.log(cu, "PUNISH_USER", "USER", userId,
                "警告用户 " + user.getString("nickname") + "：" + remark);
        return toVO(user);
    }

    public AdminUserVO changeStatus(String userId, AdminRequests.AccountStatusRequest req, CurrentUser cu) {
        Document user = requireUserDoc(userId);
        String target = req == null || req.getAccountStatus() == null ? null : req.getAccountStatus().trim();
        if (target == null || !USER_STATUSES.contains(target)) {
            throw BizException.badRequest("账号状态只能是 NORMAL / LIMITED / BANNED");
        }
        if (userId.equals(cu.getId())) {
            throw BizException.badRequest("不能处罚管理员本人");
        }
        if (Constants.ROLE_ADMIN.equals(user.getString("role"))) {
            throw BizException.badRequest("不能处罚管理员账号");
        }
        String remark = req.getRemark() == null ? "" : req.getRemark().trim();
        if (remark.length() > 200) {
            throw BizException.badRequest("原因不能超过 200 字");
        }
        LocalDateTime now = DateTimeUtil.now();
        mongo.updateFirst(Query.query(Criteria.where("_id").is(user.getObjectId("_id"))),
                new Update().set("status", target)
                        .set("statusReason", remark)
                        .set("statusUpdatedBy", new ObjectId(cu.getId()))
                        .set("statusUpdatedAt", now)
                        .set("updatedAt", now), "user");
        String nickname = user.getString("nickname");
        String label;
        String title;
        String content;
        if ("LIMITED".equals(target)) {
            label = "限制账号";
            title = "账号已被限制";
            content = "你的账号已被限制发布和交易" + (remark.isEmpty() ? "。" : "，原因：" + remark + "。");
        } else if ("BANNED".equals(target)) {
            label = "封禁账号";
            title = "账号已被封禁";
            content = "你的账号已被封禁" + (remark.isEmpty() ? "。" : "，原因：" + remark + "。");
        } else {
            label = "恢复账号";
            title = "账号已恢复正常";
            content = "你的账号已恢复正常状态" + (remark.isEmpty() ? "。" : "，说明：" + remark + "。");
        }
        noticePusher.toUser(userId, title, content, null, null);
        operLogService.log(cu, "PUNISH_USER", "USER", userId,
                label + " " + nickname + (remark.isEmpty() ? "" : "：" + remark));
        Document fresh = mongo.findById(user.getObjectId("_id"), Document.class, "user");
        return toVO(fresh);
    }

    // ------------------------------------------------------------ 工具

    private Document requireUserDoc(String userId) {
        if (!ObjectId.isValid(userId)) {
            throw BizException.notFound("用户不存在");
        }
        Document d = mongo.findById(new ObjectId(userId), Document.class, "user");
        if (d == null) {
            throw BizException.notFound("用户不存在");
        }
        return d;
    }

    private AdminUserVO toVO(Document d) {
        AdminUserVO v = new AdminUserVO();
        v.setId(hex(d.getObjectId("_id")));
        v.setPhone(d.getString("phone"));
        v.setEmail(d.getString("email"));
        v.setNickname(d.getString("nickname"));
        v.setRole(d.getString("role"));
        v.setCampus(d.getString("campus"));
        v.setCollege(orEmpty(d.getString("college")));
        v.setStudentNo(orEmpty(d.getString("studentNo")));
        v.setRealName(orEmpty(d.getString("realName")));
        v.setBuilding(orEmpty(d.getString("building")));
        v.setContact(orEmpty(d.getString("contact")));
        v.setRealNameStatus(d.getString("realNameStatus"));
        v.setRealNameRejectReason(orEmpty(d.getString("realNameRejectReason")));
        v.setRealNameReviewedBy(hex(d.getObjectId("realNameReviewedBy")));
        v.setRealNameReviewedAt(toLdt(d.get("realNameReviewedAt")));
        v.setStatus(d.getString("status"));
        v.setStatusReason(d.getString("statusReason"));
        v.setCreditScore(num(d.get("creditScore")));
        v.setCreatedAt(toLdt(d.get("createdAt")));
        v.setLastLoginAt(toLdt(d.get("lastLoginAt")));
        return v;
    }

    private static Integer num(Object v) {
        return v instanceof Number n ? n.intValue() : null;
    }

    private static LocalDateTime toLdt(Object v) {
        if (v instanceof Date d) {
            return LocalDateTime.ofInstant(d.toInstant(), DateTimeUtil.ZONE);
        }
        if (v instanceof LocalDateTime l) {
            return l;
        }
        return null;
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private static String hex(ObjectId id) {
        return id == null ? null : id.toHexString();
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }
}
