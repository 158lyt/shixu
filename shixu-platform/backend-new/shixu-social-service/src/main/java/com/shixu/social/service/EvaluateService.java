package com.shixu.social.service;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.ErrorCode;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.ServiceItemBrief;
import com.shixu.common.dto.UserBrief;
import com.shixu.social.dto.EvaluateRequest;
import com.shixu.social.dto.EvaluateVO;
import com.shixu.social.entity.Appoint;
import com.shixu.social.entity.Evaluate;
import com.shixu.social.feign.RemoteServices;
import com.shixu.social.support.Util;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 评价：
 *  - 只有 COMPLETED 且当前时间不超过 evaluateDeadline（完成时间 + 7 天）才能评；同一预约同一评价人只能评一次
 *  - 被评价人由调用者身份推导：发起方评接收方，接收方评发起方；服务预约只有学生评服务商并写 merchantId
 *  - 信用分加 (score − 3) × 2（用户服务截断到 0–150）；服务评价重算店铺 avgScore / evaluateCount
 */
@Service
public class EvaluateService {

    private final MongoTemplate mongo;
    private final RemoteServices remote;
    private final NoticeService noticeService;
    private final AppointService appointService;

    public EvaluateService(MongoTemplate mongo, RemoteServices remote, NoticeService noticeService,
                           AppointService appointService) {
        this.mongo = mongo;
        this.remote = remote;
        this.noticeService = noticeService;
        this.appointService = appointService;
    }

    // ------------------------------------------------------------ 提交评价

    public EvaluateVO create(EvaluateRequest req, CurrentUser cu) {
        cu.requireRealNameUser();
        if (req == null || !Util.hasText(req.getAppointId()) || !ObjectId.isValid(req.getAppointId().trim())) {
            throw BizException.badRequest("预约不存在");
        }
        Appoint a = appointService.requireAppoint(req.getAppointId().trim());
        boolean isFrom = a.getFromUserId() != null && a.getFromUserId().toHexString().equals(cu.getId());
        boolean isTo = a.getToUserId() != null && a.getToUserId().toHexString().equals(cu.getId());
        if (!isFrom && !isTo) {
            throw BizException.forbidden("无权评价该预约");
        }
        boolean isService = a.getServiceId() != null;
        // 服务预约只有学生评服务商，服务商不能评学生
        if (isService && !isFrom) {
            throw new BizException(ErrorCode.FORBIDDEN, "服务预约仅支持学生评价服务商");
        }
        if (!"COMPLETED".equals(a.getStatus())) {
            throw BizException.conflict("预约未完成，不能评价");
        }
        LocalDateTime now = DateTimeUtil.now();
        if (a.getEvaluateDeadline() == null || now.isAfter(a.getEvaluateDeadline())) {
            throw BizException.conflict("评价已截止");
        }
        if (req.getScore() == null || req.getScore() < 1 || req.getScore() > 5) {
            throw BizException.badRequest("评分需为 1–5 星");
        }
        String content = Util.trim(req.getContent());
        if (content == null || content.isEmpty() || content.length() > 500) {
            throw BizException.badRequest("评价内容需为 1–500 字");
        }
        List<String> images = new ArrayList<>();
        if (req.getImages() != null) {
            if (req.getImages().size() > 3) {
                throw BizException.badRequest("评价图片最多 3 张");
            }
            for (String s : req.getImages()) {
                String v = s == null ? "" : s.trim();
                if (v.isEmpty() || v.length() > 200) {
                    throw BizException.badRequest("评价图片路径不能为空且不超过 200 字");
                }
                images.add(v);
            }
        }
        ObjectId from = new ObjectId(cu.getId());
        ObjectId to = isFrom ? a.getToUserId() : a.getFromUserId();
        boolean dup = mongo.exists(Query.query(Criteria.where("appointId").is(a.getId()).and("fromUserId").is(from)),
                "evaluate");
        if (dup) {
            throw BizException.conflict("你已评价过该预约");
        }
        Evaluate e = new Evaluate();
        e.setAppointId(a.getId());
        e.setFromUserId(from);
        e.setToUserId(to);
        e.setGoodsId(isService ? null : a.getGoodsId());
        e.setServiceId(isService ? a.getServiceId() : null);
        e.setMerchantId(isService ? a.getMerchantId() : null);
        e.setScore(req.getScore());
        e.setContent(content);
        e.setImages(images);
        e.setSchool(a.getSchool());
        e.setCampus(a.getCampus());
        e.setCreatedAt(now);
        try {
            mongo.insert(e, "evaluate");
        } catch (DuplicateKeyException ex) {
            throw BizException.conflict("你已评价过该预约");
        }

        // 被评价人信用分：(score − 3) × 2，用户服务截断到 0–150
        remote.adjustCredit(to.toHexString(), (req.getScore() - 3) * 2);

        // 服务评价：按 merchantId 重算店铺 avgScore / evaluateCount
        if (e.getMerchantId() != null) {
            List<Evaluate> all = mongo.find(Query.query(Criteria.where("merchantId").is(e.getMerchantId())),
                    Evaluate.class, "evaluate");
            double sum = 0;
            for (Evaluate x : all) {
                sum += x.getScore() == null ? 0 : x.getScore();
            }
            double avg = all.isEmpty() ? 0 : Math.round(sum / all.size() * 100.0) / 100.0;
            remote.updateMerchantScore(e.getMerchantId().toHexString(), avg, all.size());
        }

        String excerpt = content.length() > 80 ? content.substring(0, 80) + "…" : content;
        noticeService.notifyUser(to.toHexString(), Constants.NOTICE_EVALUATE, "收到一条新评价",
                cu.getNickname() + " 给了你 " + req.getScore() + " 星评价：" + excerpt,
                Constants.BIZ_EVALUATE, e.getId().toHexString(), e.getSchool(), e.getCampus());
        return toOne(e);
    }

    // ------------------------------------------------------------ 查询

    public Map<String, Object> check(String appointId, CurrentUser cu) {
        Appoint a = appointService.requireAppoint(appointId);
        boolean isFrom = a.getFromUserId() != null && a.getFromUserId().toHexString().equals(cu.getId());
        boolean isTo = a.getToUserId() != null && a.getToUserId().toHexString().equals(cu.getId());
        if (!isFrom && !isTo && !cu.isAdmin()) {
            throw BizException.forbidden("无权查看该预约的评价状态");
        }
        boolean evaluated = mongo.exists(Query.query(Criteria.where("appointId").is(a.getId())
                .and("fromUserId").is(new ObjectId(cu.getId()))), "evaluate");
        boolean isService = a.getServiceId() != null;
        LocalDateTime now = DateTimeUtil.now();
        boolean expired = a.getEvaluateDeadline() == null || now.isAfter(a.getEvaluateDeadline());
        // 可评价：已完成 + 未过截止时间 + 自己还没评 + 非管理员 +（服务预约只有发起方学生可评）
        boolean canEvaluate = "COMPLETED".equals(a.getStatus()) && !expired && !evaluated && !cu.isAdmin()
                && (!isService || isFrom);
        Map<String, Object> res = new HashMap<>();
        res.put("evaluated", evaluated);
        res.put("canEvaluate", canEvaluate);
        res.put("deadline", a.getEvaluateDeadline());
        res.put("role", isFrom ? "FROM" : "TO");
        return res;
    }

    /** 公开：某用户收到的评价 */
    public PageResult<EvaluateVO> byUser(String userId, Integer page, Integer size) {
        if (!ObjectId.isValid(userId)) {
            throw BizException.badRequest("用户不存在");
        }
        return pageQuery(Criteria.where("toUserId").is(new ObjectId(userId)), page, size);
    }

    /** 公开：物品相关评价 */
    public PageResult<EvaluateVO> byGoods(String goodsId, Integer page, Integer size) {
        if (!ObjectId.isValid(goodsId)) {
            throw BizException.badRequest("物品不存在");
        }
        return pageQuery(Criteria.where("goodsId").is(new ObjectId(goodsId)), page, size);
    }

    /** 我收到的评价 */
    public PageResult<EvaluateVO> myReceived(CurrentUser cu, Integer page, Integer size) {
        return pageQuery(Criteria.where("toUserId").is(new ObjectId(cu.getId())), page, size);
    }

    /** 服务商：自己店铺收到的评价 */
    public PageResult<EvaluateVO> merchantReceived(CurrentUser cu, Integer page, Integer size) {
        cu.requireMerchant();
        MerchantBrief m = remote.merchantByUser(cu.getId());
        if (m == null || !Constants.MERCHANT_APPROVED.equals(m.getStatus())) {
            throw BizException.forbidden("店铺未通过审核或已停业整顿，暂不能查看评价");
        }
        return pageQuery(Criteria.where("merchantId").is(new ObjectId(m.getId())), page, size);
    }

    // ------------------------------------------------------------ 回复

    public EvaluateVO reply(String id, String replyText, CurrentUser cu) {
        if (!ObjectId.isValid(id)) {
            throw BizException.notFound("评价不存在");
        }
        Evaluate e = mongo.findById(new ObjectId(id), Evaluate.class, "evaluate");
        if (e == null) {
            throw BizException.notFound("评价不存在");
        }
        if (e.getToUserId() == null || !e.getToUserId().toHexString().equals(cu.getId())) {
            throw BizException.forbidden("只有被评价方可以回复评价");
        }
        String text = Util.trim(replyText);
        if (text == null || text.isEmpty() || text.length() > 500) {
            throw BizException.badRequest("回复内容需为 1–500 字");
        }
        if (Util.hasText(e.getReply())) {
            throw BizException.conflict("该评价已回复过，不能重复回复");
        }
        LocalDateTime now = DateTimeUtil.now();
        e.setReply(text);
        e.setReplyAt(now);
        mongo.save(e, "evaluate");
        noticeService.notifyUser(e.getFromUserId().toHexString(), Constants.NOTICE_EVALUATE, "你的评价收到了回复",
                "对方回复了你的评价：" + (text.length() > 80 ? text.substring(0, 80) + "…" : text),
                Constants.BIZ_EVALUATE, e.getId().toHexString(), e.getSchool(), e.getCampus());
        return toOne(e);
    }

    // ------------------------------------------------------------ 内部工具

    private PageResult<EvaluateVO> pageQuery(Criteria criteria, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        long total = mongo.count(Query.query(criteria), Evaluate.class, "evaluate");
        List<Evaluate> list = mongo.find(Query.query(criteria)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Evaluate.class, "evaluate");
        return PageResult.of(toVOs(list), total, p, s);
    }

    private EvaluateVO toOne(Evaluate e) {
        return toVOs(List.of(e)).get(0);
    }

    private List<EvaluateVO> toVOs(List<Evaluate> list) {
        if (list.isEmpty()) {
            return new ArrayList<>();
        }
        Set<String> userIds = new HashSet<>();
        Set<String> goodsIds = new HashSet<>();
        Set<String> serviceIds = new HashSet<>();
        for (Evaluate e : list) {
            if (e.getFromUserId() != null) {
                userIds.add(e.getFromUserId().toHexString());
            }
            if (e.getGoodsId() != null) {
                goodsIds.add(e.getGoodsId().toHexString());
            }
            if (e.getServiceId() != null) {
                serviceIds.add(e.getServiceId().toHexString());
            }
        }
        Map<String, UserBrief> userMap = new HashMap<>(remote.users(userIds));
        Map<String, GoodsBrief> goodsMap = new HashMap<>(remote.goodsBatch(goodsIds));
        Map<String, ServiceItemBrief> serviceMap = new HashMap<>(remote.services(serviceIds));
        List<EvaluateVO> out = new ArrayList<>();
        for (Evaluate e : list) {
            EvaluateVO v = new EvaluateVO();
            v.setId(Util.hex(e.getId()));
            v.setAppointId(Util.hex(e.getAppointId()));
            v.setFromUserId(Util.hex(e.getFromUserId()));
            v.setToUserId(Util.hex(e.getToUserId()));
            v.setGoodsId(Util.hex(e.getGoodsId()));
            v.setServiceId(Util.hex(e.getServiceId()));
            v.setMerchantId(Util.hex(e.getMerchantId()));
            v.setScore(e.getScore());
            v.setContent(e.getContent());
            v.setImages(e.getImages() == null ? new ArrayList<>() : e.getImages());
            v.setReply(e.getReply());
            v.setReplyAt(e.getReplyAt());
            v.setSchool(e.getSchool());
            v.setCampus(e.getCampus());
            v.setCreatedAt(e.getCreatedAt());
            String fromId = Util.hex(e.getFromUserId());
            UserBrief reviewer = userMap.get(fromId);
            if (reviewer == null && fromId != null) {
                reviewer = remote.user(fromId);
            }
            String nick = reviewer == null ? null : reviewer.getNickname();
            v.setFromNickname(nick);
            v.setReviewerName(nick);
            if (e.getGoodsId() != null) {
                GoodsBrief g = goodsMap.get(e.getGoodsId().toHexString());
                if (g == null) {
                    g = remote.goods(e.getGoodsId().toHexString());
                }
                if (g != null) {
                    v.setGoodsTitle(g.getTitle());
                }
            }
            if (e.getServiceId() != null) {
                ServiceItemBrief s = serviceMap.get(e.getServiceId().toHexString());
                if (s == null) {
                    s = remote.service(e.getServiceId().toHexString());
                }
                if (s != null) {
                    v.setServiceName(s.getName());
                }
            }
            out.add(v);
        }
        return out;
    }
}
