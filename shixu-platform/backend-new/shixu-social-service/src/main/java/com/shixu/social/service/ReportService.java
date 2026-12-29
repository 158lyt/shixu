package com.shixu.social.service;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.UserBrief;
import com.shixu.social.dto.ReportRequest;
import com.shixu.social.dto.ReportVO;
import com.shixu.social.entity.Appoint;
import com.shixu.social.entity.ChatRecord;
import com.shixu.social.entity.Evaluate;
import com.shixu.social.entity.Report;
import com.shixu.social.feign.RemoteServices;
import com.shixu.social.support.Util;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 举报：不信任前端传的归属人和快照，由后端按 targetType 查对象后固化 targetOwnerId、targetSnapshot、
 * targetName；school / campus 取举报人快照；同一举报人对同一对象已有待处理举报返回 409。
 */
@Service
public class ReportService {

    public static final Set<String> TARGET_TYPES = Set.of("GOODS", "USER", "MERCHANT", "EVALUATE", "CHAT", "APPOINT");
    public static final Set<String> CATEGORIES = Set.of("FAKE", "PROHIBITED", "FRAUD", "ABUSE", "BREACH", "OVERCHARGE", "OTHER");

    private final MongoTemplate mongo;
    private final RemoteServices remote;

    public ReportService(MongoTemplate mongo, RemoteServices remote) {
        this.mongo = mongo;
        this.remote = remote;
    }

    public String create(ReportRequest req, CurrentUser cu) {
        cu.requireNotAdmin();
        if (req == null) {
            throw BizException.badRequest("请求参数不能为空");
        }
        String targetType = Util.trim(req.getTargetType());
        if (targetType == null || !TARGET_TYPES.contains(targetType)) {
            throw BizException.badRequest("举报对象类型不正确");
        }
        String targetId = Util.trim(req.getTargetId());
        if (targetId == null || !ObjectId.isValid(targetId)) {
            throw BizException.badRequest("被举报对象不存在");
        }
        String category = Util.trim(req.getCategory());
        if (category == null || !CATEGORIES.contains(category)) {
            throw BizException.badRequest("举报类型不正确");
        }
        String description = Util.trim(req.getDescription());
        if (description == null || description.length() < 2 || description.length() > 300) {
            throw BizException.badRequest("举报说明需为 2–300 字");
        }
        List<String> evidence = new ArrayList<>();
        if (req.getEvidenceImages() != null) {
            if (req.getEvidenceImages().size() > 3) {
                throw BizException.badRequest("证据图片最多 3 张");
            }
            for (String s : req.getEvidenceImages()) {
                String v = s == null ? "" : s.trim();
                if (v.isEmpty() || v.length() > 200) {
                    throw BizException.badRequest("证据图片路径不能为空且不超过 200 字");
                }
                evidence.add(v);
            }
        }

        ObjectId targetOid = new ObjectId(targetId);
        ObjectId ownerId;
        Report.TargetSnapshot snap = new Report.TargetSnapshot();
        String targetName;
        switch (targetType) {
            case "GOODS" -> {
                GoodsBrief g = remote.goods(targetId);
                if (g == null) {
                    throw BizException.notFound("被举报的物品不存在");
                }
                ownerId = Util.oid(g.getUserId());
                snap.setTitle(Util.truncate(g.getTitle(), 100));
                snap.setExcerpt(Util.truncate(g.getDescription(), 200));
                snap.setImage(emptyToNull(Util.truncate(g.getCover(), 200)));
                targetName = Util.truncate(g.getTitle(), 100);
            }
            case "USER" -> {
                if (targetId.equals(cu.getId())) {
                    throw BizException.badRequest("不能举报自己");
                }
                UserBrief u = remote.user(targetId);
                if (u == null) {
                    throw BizException.notFound("被举报的用户不存在");
                }
                ownerId = targetOid;
                snap.setTitle(Util.truncate(u.getNickname(), 100));
                snap.setImage(emptyToNull(Util.truncate(u.getAvatar(), 200)));
                targetName = Util.truncate(u.getNickname(), 100);
            }
            case "MERCHANT" -> {
                MerchantBrief m = remote.merchant(targetId);
                if (m == null) {
                    throw BizException.notFound("被举报的服务商不存在");
                }
                ownerId = Util.oid(m.getUserId());
                snap.setTitle(Util.truncate(m.getName(), 100));
                snap.setExcerpt(Util.truncate(Util.hasText(m.getDescription()) ? m.getDescription() : m.getServiceScope(), 200));
                snap.setImage(emptyToNull(Util.truncate(m.getLicenseImage(), 200)));
                targetName = Util.truncate(m.getName(), 100);
            }
            case "EVALUATE" -> {
                Evaluate e = mongo.findById(targetOid, Evaluate.class, "evaluate");
                if (e == null) {
                    throw BizException.notFound("被举报的评价不存在");
                }
                // 评价的"被举报人/责任人"是写评价的人（fromUserId），被评价人（toUserId）往往是举报人本身
                ownerId = e.getFromUserId();
                snap.setTitle(Util.truncate("评价：" + e.getContent(), 100));
                snap.setExcerpt(Util.truncate(e.getContent(), 200));
                snap.setImage(e.getImages() != null && !e.getImages().isEmpty()
                        ? emptyToNull(Util.truncate(e.getImages().get(0), 200)) : null);
                targetName = Util.truncate(e.getContent(), 100);
            }
            case "CHAT" -> {
                ChatRecord c = mongo.findById(targetOid, ChatRecord.class, "chat_record");
                if (c == null) {
                    throw BizException.notFound("被举报的聊天消息不存在");
                }
                if (c.getParticipants() == null || !c.getParticipants().contains(new ObjectId(cu.getId()))) {
                    throw BizException.forbidden("只能举报自己参与的聊天消息");
                }
                ownerId = c.getSenderId();
                snap.setTitle("聊天消息");
                snap.setExcerpt(Util.truncate(c.getContent(), 200));
                snap.setImage("IMAGE".equals(c.getMsgType()) ? emptyToNull(Util.truncate(c.getContent(), 200)) : null);
                targetName = Util.truncate(c.getContent(), 100);
            }
            default -> { // APPOINT
                Appoint a = mongo.findById(targetOid, Appoint.class, "appoint");
                if (a == null) {
                    throw BizException.notFound("被举报的预约不存在");
                }
                boolean isFrom = a.getFromUserId() != null && a.getFromUserId().toHexString().equals(cu.getId());
                boolean isTo = a.getToUserId() != null && a.getToUserId().toHexString().equals(cu.getId());
                if (!isFrom && !isTo) {
                    throw BizException.forbidden("只能举报自己参与的预约");
                }
                // APPOINT 的被举报人取举报人的对方
                ownerId = isFrom ? a.getToUserId() : a.getFromUserId();
                String title = a.getTargetSnapshot() != null && Util.hasText(a.getTargetSnapshot().getTitle())
                        ? a.getTargetSnapshot().getTitle() : "预约";
                snap.setTitle(Util.truncate(title, 100));
                snap.setExcerpt(Util.truncate(Util.hasText(a.getRemark()) ? a.getRemark() : "预约履约纠纷", 200));
                snap.setImage(a.getTargetSnapshot() != null && Util.hasText(a.getTargetSnapshot().getCover())
                        ? emptyToNull(Util.truncate(a.getTargetSnapshot().getCover(), 200)) : null);
                targetName = Util.truncate(title, 100);
            }
        }

        ObjectId reporterId = new ObjectId(cu.getId());
        boolean dup = mongo.exists(Query.query(Criteria.where("reporterId").is(reporterId)
                .and("targetType").is(targetType).and("targetId").is(targetOid).and("status").is("PENDING")), "report");
        if (dup) {
            throw BizException.conflict("你已举报过该对象，请等待处理结果");
        }
        Report r = new Report();
        r.setReporterId(reporterId);
        r.setTargetType(targetType);
        r.setTargetId(targetOid);
        r.setTargetOwnerId(ownerId);
        r.setTargetSnapshot(snap);
        r.setTargetName(targetName);
        r.setCategory(category);
        r.setDescription(description);
        r.setEvidenceImages(evidence);
        r.setStatus("PENDING");
        r.setSchool(Util.hasText(cu.getSchool()) ? cu.getSchool() : Constants.SCHOOL);
        r.setCampus(Constants.isValidCampus(cu.getCampus()) ? cu.getCampus() : "HANGKONG");
        r.setCreatedAt(DateTimeUtil.now());
        try {
            mongo.insert(r, "report");
        } catch (DuplicateKeyException e) {
            throw BizException.conflict("你已举报过该对象，请等待处理结果");
        }
        return r.getId().toHexString();
    }

    public PageResult<ReportVO> mine(CurrentUser cu, Integer page, Integer size) {
        cu.requireNotAdmin();
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        Criteria c = Criteria.where("reporterId").is(new ObjectId(cu.getId()));
        long total = mongo.count(Query.query(c), Report.class, "report");
        List<Report> list = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Report.class, "report");
        List<ReportVO> out = new ArrayList<>();
        for (Report r : list) {
            out.add(toVO(r));
        }
        return PageResult.of(out, total, p, s);
    }

    public static ReportVO toVO(Report r) {
        ReportVO v = new ReportVO();
        v.setId(Util.hex(r.getId()));
        v.setTargetType(r.getTargetType());
        v.setTargetId(Util.hex(r.getTargetId()));
        Report.TargetSnapshot snap = r.getTargetSnapshot();
        if (snap != null) {
            ReportVO.TargetSnapshotVO t = new ReportVO.TargetSnapshotVO();
            t.setTitle(snap.getTitle());
            t.setExcerpt(snap.getExcerpt());
            t.setImage(snap.getImage());
            v.setTargetSnapshot(t);
            v.setTargetTitle(snap.getTitle());
        }
        v.setTargetName(Util.hasText(r.getTargetName()) ? r.getTargetName() : (snap == null ? null : snap.getTitle()));
        v.setCategory(r.getCategory());
        v.setDescription(r.getDescription());
        v.setEvidenceImages(r.getEvidenceImages() == null ? new ArrayList<>() : r.getEvidenceImages());
        v.setStatus(r.getStatus());
        v.setHandleResult(r.getHandleResult());
        v.setPunishAction(r.getPunishAction());
        v.setHandledAt(r.getHandledAt());
        v.setCreatedAt(r.getCreatedAt());
        return v;
    }

    private static String emptyToNull(String s) {
        return Util.hasText(s) ? s : null;
    }
}
