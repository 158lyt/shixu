package com.shixu.merchant.service;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.ErrorCode;
import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.RoleChangeRequest;
import com.shixu.common.dto.ScoreUpdateRequest;
import com.shixu.merchant.dto.AdminAuditRequest;
import com.shixu.merchant.dto.MerchantApplyRequest;
import com.shixu.merchant.dto.MerchantVO;
import com.shixu.merchant.entity.Merchant;
import com.shixu.merchant.feign.UserClient;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 服务商入驻与店铺：
 *  - 一个账号只有一条服务商记录；被驳回后重新提交回到 PENDING 并清空审核字段
 *  - 审核通过时后端把该用户 role 改为 MERCHANT；驳回保持 STUDENT 不变；停业整顿和恢复营业不改角色
 *  - 停业整顿（APPROVED → SUSPENDED）时把名下 ON 的服务项目全部置为 OFF
 */
@Slf4j
@Service
public class MerchantService {

    public static final java.util.Set<String> MERCHANT_STATUSES = java.util.Set.of("PENDING", "APPROVED", "REJECTED", "SUSPENDED");

    private final MongoTemplate mongo;
    private final UserClient userClient;

    public MerchantService(MongoTemplate mongo, UserClient userClient) {
        this.mongo = mongo;
        this.userClient = userClient;
    }

    // ------------------------------------------------------------ 入驻申请

    public MerchantVO apply(MerchantApplyRequest req, CurrentUser cu) {
        if (cu.isAdmin()) {
            throw BizException.forbidden("管理员账号不能申请入驻");
        }
        if (req == null) {
            throw BizException.badRequest("请求参数不能为空");
        }
        Merchant existing = findByUserRaw(new ObjectId(cu.getId()));
        if (existing != null) {
            if ("PENDING".equals(existing.getStatus())) {
                throw BizException.conflict("入驻申请正在审核中，请耐心等待");
            }
            if ("APPROVED".equals(existing.getStatus())) {
                throw BizException.conflict("你已是入驻服务商，无需重复申请");
            }
            if ("SUSPENDED".equals(existing.getStatus())) {
                throw BizException.conflict("店铺处于停业整顿状态，暂不能重新申请");
            }
            // REJECTED → 重新提交：回到 PENDING 并清空审核字段
        }
        String name = trim(req.getName());
        if (name == null || name.length() < 2 || name.length() > 30) {
            throw BizException.badRequest("店铺名称长度需为 2–30 字");
        }
        String contact = trim(req.getContact());
        if (contact == null || contact.isEmpty() || contact.length() > 50) {
            throw BizException.badRequest("请填写联系信息（不超过 50 字）");
        }
        String scope = trim(req.getServiceScope());
        if (scope == null || scope.isEmpty() || scope.length() > 100) {
            throw BizException.badRequest("请填写服务范围（不超过 100 字）");
        }
        String license = trim(req.getLicenseImage());
        if (license != null && license.length() > 200) {
            throw BizException.badRequest("资质图片路径不能超过 200 字");
        }
        String description = trim(req.getDescription());
        if (description != null && description.length() > 200) {
            throw BizException.badRequest("店铺简介不能超过 200 字");
        }
        String campus = hasText(req.getCampus()) ? req.getCampus().trim() : cu.getCampus();
        if (!Constants.isValidCampus(campus)) {
            throw BizException.badRequest("校区只能是航空港校区（HANGKONG）或龙泉校区（LONGQUAN）");
        }
        LocalDateTime now = DateTimeUtil.now();
        Merchant m = existing != null ? existing : new Merchant();
        if (existing == null) {
            m.setUserId(new ObjectId(cu.getId()));
            m.setSchool(Constants.SCHOOL);
            m.setAvgScore(0.0);
            m.setEvaluateCount(0);
            m.setCreatedAt(now);
        }
        m.setName(name);
        m.setContact(contact);
        m.setLicenseImage(license == null ? "" : license);
        m.setServiceScope(scope);
        m.setDescription(description == null ? "" : description);
        m.setCampus(campus);
        m.setStatus("PENDING");
        m.setAdminRemark("");
        m.setReviewedBy(null);
        m.setReviewedAt(null);
        m.setUpdatedAt(now);
        try {
            mongo.save(m, "merchant");
        } catch (DuplicateKeyException e) {
            throw BizException.conflict("你已提交过入驻申请");
        }
        return MerchantVO.from(m);
    }

    /** 我的入驻信息：没申请过返回 { status: 'NONE' } */
    public MerchantVO me(CurrentUser cu) {
        Merchant m = findByUserRaw(new ObjectId(cu.getId()));
        if (m == null) {
            MerchantVO v = new MerchantVO();
            v.setStatus(Constants.MERCHANT_NONE);
            return v;
        }
        return MerchantVO.from(m);
    }

    /** 公开：已入驻（APPROVED）服务商分页 */
    public PageResult<MerchantVO> list(String campus, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        List<Criteria> ands = new ArrayList<>();
        ands.add(Criteria.where("status").is(Constants.MERCHANT_APPROVED));
        if (hasText(campus)) {
            if (!Constants.isValidCampus(campus.trim())) {
                throw BizException.badRequest("校区不正确");
            }
            ands.add(Criteria.where("campus").is(campus.trim()));
        }
        Criteria c = new Criteria().andOperator(ands.toArray(new Criteria[0]));
        long total = mongo.count(Query.query(c), Merchant.class, "merchant");
        List<Merchant> list = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Merchant.class, "merchant");
        List<MerchantVO> out = new ArrayList<>();
        for (Merchant m : list) {
            out.add(MerchantVO.from(m));
        }
        return PageResult.of(out, total, p, s);
    }

    // ------------------------------------------------------------ 内部接口（Feign）

    public MerchantBrief brief(String id) {
        if (!ObjectId.isValid(id)) {
            return null;
        }
        Merchant m = mongo.findById(new ObjectId(id), Merchant.class, "merchant");
        return m == null ? null : toBrief(m);
    }

    public MerchantBrief briefByUser(String userId) {
        if (!ObjectId.isValid(userId)) {
            return null;
        }
        Merchant m = findByUserRaw(new ObjectId(userId));
        return m == null ? null : toBrief(m);
    }

    /** 服务评价写入后回写店铺 avgScore / evaluateCount */
    public void updateScore(String merchantId, ScoreUpdateRequest req) {
        if (!ObjectId.isValid(merchantId)) {
            throw BizException.notFound("服务商不存在");
        }
        Merchant m = mongo.findById(new ObjectId(merchantId), Merchant.class, "merchant");
        if (m == null) {
            throw BizException.notFound("服务商不存在");
        }
        double avg = req == null || req.getAvgScore() == null ? 0 : req.getAvgScore();
        avg = Math.max(0, Math.min(5, Math.round(avg * 100.0) / 100.0));
        int count = req == null || req.getEvaluateCount() == null ? 0 : Math.max(0, req.getEvaluateCount());
        m.setAvgScore(avg);
        m.setEvaluateCount(count);
        m.setUpdatedAt(DateTimeUtil.now());
        mongo.save(m, "merchant");
    }

    // ------------------------------------------------------------ 管理端内部接口

    public PageResult<MerchantVO> adminList(String status, String keyword, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        List<Criteria> ands = new ArrayList<>();
        if (hasText(status)) {
            if (!MERCHANT_STATUSES.contains(status.trim())) {
                throw BizException.badRequest("服务商状态不正确");
            }
            ands.add(Criteria.where("status").is(status.trim()));
        }
        if (hasText(keyword)) {
            String rx = Pattern.quote(keyword.trim());
            ands.add(new Criteria().orOperator(
                    Criteria.where("name").regex(rx, "i"),
                    Criteria.where("contact").regex(rx, "i"),
                    Criteria.where("serviceScope").regex(rx, "i")));
        }
        Criteria c = ands.isEmpty() ? new Criteria() : new Criteria().andOperator(ands.toArray(new Criteria[0]));
        long total = mongo.count(Query.query(c), Merchant.class, "merchant");
        List<Merchant> list = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Merchant.class, "merchant");
        List<MerchantVO> out = new ArrayList<>();
        for (Merchant m : list) {
            out.add(MerchantVO.from(m));
        }
        return PageResult.of(out, total, p, s);
    }

    /**
     * 服务商审核：
     *  PENDING → APPROVED / REJECTED（通过时把对应用户 role 改为 MERCHANT）
     *  APPROVED → SUSPENDED（停业整顿，名下 ON 的服务项目全部置 OFF）
     *  SUSPENDED → APPROVED（恢复营业）
     */
    public MerchantBrief adminAudit(String id, AdminAuditRequest req) {
        if (!ObjectId.isValid(id)) {
            throw BizException.notFound("服务商不存在");
        }
        Merchant m = mongo.findById(new ObjectId(id), Merchant.class, "merchant");
        if (m == null) {
            throw BizException.notFound("服务商不存在");
        }
        String target = req == null || req.getStatus() == null ? null : req.getStatus().trim();
        String remark = req == null || req.getRemark() == null ? "" : req.getRemark().trim();
        if (remark.length() > 200) {
            throw BizException.badRequest("备注或原因不能超过 200 字");
        }
        LocalDateTime now = DateTimeUtil.now();
        String cur = m.getStatus();
        if ("PENDING".equals(cur) && "APPROVED".equals(target)) {
            // 先改账号角色（失败则抛 503，不改店铺状态），再置 APPROVED
            try {
                Result<Void> r = userClient.changeRole(m.getUserId().toHexString(), new RoleChangeRequest(Constants.ROLE_MERCHANT));
                if (r == null || r.getCode() != 0) {
                    throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "用户服务暂时不可用，请稍后再试");
                }
            } catch (BizException e) {
                throw e;
            } catch (Exception e) {
                log.warn("修改用户角色失败 userId={}: {}", m.getUserId(), e.getMessage());
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "用户服务暂时不可用，请稍后再试");
            }
            m.setStatus("APPROVED");
            m.setReviewedBy(oid(req.getAdminId()));
            m.setReviewedAt(now);
            m.setAdminRemark(remark);
        } else if ("PENDING".equals(cur) && "REJECTED".equals(target)) {
            m.setStatus("REJECTED");
            m.setReviewedBy(oid(req.getAdminId()));
            m.setReviewedAt(now);
            m.setAdminRemark(remark.isEmpty() ? "审核未通过" : remark);
        } else if ("APPROVED".equals(cur) && "SUSPENDED".equals(target)) {
            m.setStatus("SUSPENDED");
            m.setAdminRemark(remark.isEmpty() ? "停业整顿" : remark);
            // 名下 ON 的服务项目全部置为 OFF
            mongo.updateMulti(Query.query(Criteria.where("merchantId").is(m.getId()).and("status").is("ON")),
                    new Update().set("status", "OFF").set("updatedAt", now), "service_item");
        } else if ("SUSPENDED".equals(cur) && "APPROVED".equals(target)) {
            m.setStatus("APPROVED");
            m.setAdminRemark(remark);
            m.setReviewedBy(oid(req.getAdminId()));
            m.setReviewedAt(now);
        } else {
            throw BizException.conflict("当前状态不允许该操作");
        }
        m.setUpdatedAt(now);
        mongo.save(m, "merchant");
        return toBrief(m);
    }

    // ------------------------------------------------------------ 工具

    public Merchant findByUserRaw(ObjectId userId) {
        return mongo.findOne(Query.query(Criteria.where("userId").is(userId)), Merchant.class, "merchant");
    }

    public MerchantBrief toBrief(Merchant m) {
        MerchantBrief b = new MerchantBrief();
        b.setId(hex(m.getId()));
        b.setUserId(hex(m.getUserId()));
        b.setName(m.getName());
        b.setContact(m.getContact());
        b.setLicenseImage(m.getLicenseImage());
        b.setServiceScope(m.getServiceScope());
        b.setDescription(m.getDescription());
        b.setCampus(m.getCampus());
        b.setSchool(m.getSchool());
        b.setStatus(m.getStatus());
        b.setAdminRemark(m.getAdminRemark());
        b.setReviewedBy(hex(m.getReviewedBy()));
        b.setReviewedAt(m.getReviewedAt());
        b.setAvgScore(m.getAvgScore());
        b.setEvaluateCount(m.getEvaluateCount());
        b.setCreatedAt(m.getCreatedAt());
        b.setUpdatedAt(m.getUpdatedAt());
        return b;
    }

    private static ObjectId oid(String s) {
        return (s != null && ObjectId.isValid(s)) ? new ObjectId(s) : null;
    }

    private static String hex(ObjectId id) {
        return id == null ? null : id.toHexString();
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }
}
