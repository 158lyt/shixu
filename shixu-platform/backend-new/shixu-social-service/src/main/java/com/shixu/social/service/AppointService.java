package com.shixu.social.service;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.ErrorCode;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.BehaviorEvent;
import com.shixu.common.dto.CancelByGoodsRequest;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.ServiceItemBrief;
import com.shixu.common.dto.UserBrief;
import com.shixu.social.dto.AppointActionRequest;
import com.shixu.social.dto.AppointCreateRequest;
import com.shixu.social.dto.AppointVO;
import com.shixu.social.dto.ServiceAppointRequest;
import com.shixu.social.entity.Appoint;
import com.shixu.social.feign.RemoteServices;
import com.shixu.social.support.Util;
import lombok.extern.slf4j.Slf4j;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 预约与履约状态机：
 *  - PENDING 不占坑（activeFlag=false）；接收方确认后才 CONFIRMED / activeFlag=true 并锁定 lockGoodsIds 对应物品为 RESERVED
 *  - 售卖 / 置换 / 捐赠 / 服务：双方确认完成（fromConfirmed / toConfirmed）→ COMPLETED
 *  - 租赁：HANDOVER（双方确认交付）→ IN_USE（一方发起归还）→ RETURNING（对方确认归还）→ COMPLETED
 *  - 取消：PENDING 或 CONFIRMED（租赁仅 HANDOVER 阶段）可取消；过期失效由 AppointExpiryJob 统一处理
 *  - 改期：提议（reschedule PENDING）→ 对方同意 / 拒绝
 */
@Slf4j
@Service
public class AppointService {

    public static final Set<String> STATUSES = Set.of("PENDING", "CONFIRMED", "COMPLETED", "CANCELLED", "EXPIRED");

    private final MongoTemplate mongo;
    private final RemoteServices remote;
    private final NoticeService noticeService;

    public AppointService(MongoTemplate mongo, RemoteServices remote, NoticeService noticeService) {
        this.mongo = mongo;
        this.remote = remote;
        this.noticeService = noticeService;
    }

    // ------------------------------------------------------------ 发起预约

    /** 物品预约：POST /appoint */
    public AppointVO create(AppointCreateRequest req, CurrentUser cu) {
        cu.requireRealNameUser();
        if (req == null || !Util.hasText(req.getGoodsId()) || !ObjectId.isValid(req.getGoodsId().trim())) {
            throw BizException.badRequest("请选择要预约的物品");
        }
        String goodsId = req.getGoodsId().trim();
        GoodsBrief g = remote.goods(goodsId);
        if (g == null) {
            throw BizException.notFound("物品不存在");
        }
        if (!Constants.GOODS_ON_SALE.equals(g.getStatus())) {
            throw BizException.conflict("该物品当前不可预约");
        }
        if (cu.getId().equals(g.getUserId())) {
            throw BizException.badRequest("不能预约自己发布的物品");
        }
        LocalDateTime now = DateTimeUtil.now();
        if (req.getAppointTime() == null) {
            throw BizException.badRequest("请选择预约时间");
        }
        if (!req.getAppointTime().isAfter(now)) {
            throw BizException.badRequest("预约时间必须晚于当前时间");
        }
        String pickup = Util.trim(req.getPickupPlace());
        if (pickup == null || pickup.isEmpty() || pickup.length() > 50) {
            throw BizException.badRequest("请填写自提地点（不超过 50 字）");
        }
        String remark = Util.trim(req.getRemark());
        if (remark != null && remark.length() > 200) {
            throw BizException.badRequest("备注不能超过 200 字");
        }

        String mode = g.getTradeMode();
        LocalDateTime rentEndAt = null;
        ObjectId exchangeGoodsId = null;
        Appoint.ExchangeSnapshot exSnap = null;
        String exchangeItemDesc = null;
        Double priceDiff = null;
        String donateTo = null;
        List<ObjectId> lockIds = new ArrayList<>();
        lockIds.add(new ObjectId(goodsId));

        if ("RENT".equals(mode)) {
            if (req.getRentEndAt() == null) {
                throw BizException.badRequest("租赁预约必须填写归还时间");
            }
            if (!req.getRentEndAt().isAfter(req.getAppointTime())) {
                throw BizException.badRequest("归还时间必须晚于预约时间");
            }
            rentEndAt = req.getRentEndAt();
        } else if ("EXCHANGE".equals(mode)) {
            String exId = Util.trim(req.getExchangeGoodsId());
            exchangeItemDesc = Util.trim(req.getExchangeItemDesc());
            boolean hasExItem = Util.hasText(exId);
            boolean hasExDesc = Util.hasText(exchangeItemDesc);
            if (!hasExItem && !hasExDesc) {
                throw BizException.badRequest("置换预约请选择要交换的物品或填写物品描述");
            }
            if (hasExDesc && exchangeItemDesc.length() > 100) {
                throw BizException.badRequest("置换物品描述不能超过 100 字");
            }
            if (hasExItem) {
                if (!ObjectId.isValid(exId)) {
                    throw BizException.badRequest("用来交换的物品不存在");
                }
                if (exId.equals(goodsId)) {
                    throw BizException.badRequest("不能与目标物品交换同一件物品");
                }
                GoodsBrief ex = remote.goods(exId);
                if (ex == null) {
                    throw BizException.badRequest("用来交换的物品不存在");
                }
                if (!cu.getId().equals(ex.getUserId())) {
                    throw BizException.badRequest("只能选择自己发布的在售物品进行交换");
                }
                if (!Constants.GOODS_ON_SALE.equals(ex.getStatus())) {
                    throw BizException.conflict("用来交换的物品当前不在售");
                }
                exchangeGoodsId = new ObjectId(exId);
                exSnap = new Appoint.ExchangeSnapshot();
                exSnap.setGoodsId(exchangeGoodsId);
                exSnap.setTitle(ex.getTitle());
                exSnap.setCover(ex.getCover() == null ? "" : ex.getCover());
                lockIds.add(exchangeGoodsId);
            }
            priceDiff = req.getPriceDiff() == null ? 0d : req.getPriceDiff();
        } else if ("DONATE".equals(mode)) {
            donateTo = Util.trim(req.getDonateTo());
            if (donateTo == null || donateTo.isEmpty()) {
                throw BizException.badRequest("请填写捐赠去向");
            }
            if (donateTo.length() > 50) {
                throw BizException.badRequest("捐赠去向不能超过 50 字");
            }
        }

        ObjectId uid = new ObjectId(cu.getId());
        boolean dup = mongo.exists(Query.query(Criteria.where("goodsId").is(new ObjectId(goodsId))
                .and("fromUserId").is(uid).and("status").is("PENDING")), "appoint");
        if (dup) {
            throw BizException.conflict("你已对该物品发起过预约，请等待对方处理");
        }

        Appoint a = new Appoint();
        a.setFromUserId(uid);
        a.setToUserId(new ObjectId(g.getUserId()));
        a.setGoodsId(new ObjectId(goodsId));
        a.setLockGoodsIds(lockIds);
        Appoint.TargetSnapshot ts = new Appoint.TargetSnapshot();
        ts.setTitle(g.getTitle());
        ts.setCover(g.getCover() == null ? "" : g.getCover());
        ts.setPrice(g.getPrice() == null ? 0d : g.getPrice());
        ts.setRent(g.getRent());
        ts.setRentUnit(g.getRentUnit());
        ts.setDeposit(g.getDeposit() == null ? 0d : g.getDeposit());
        a.setTargetSnapshot(ts);
        a.setExchangeSnapshot(exSnap);
        a.setExchangeGoodsId(exchangeGoodsId);
        a.setExchangeItemDesc(hasTextOrNull(exchangeItemDesc));
        a.setPriceDiff(priceDiff);
        a.setDonateTo(donateTo);
        a.setTradeMode(mode);
        a.setAppointTime(req.getAppointTime());
        a.setRentEndAt(rentEndAt);
        a.setPickupPlace(pickup);
        a.setRemark(hasTextOrNull(remark));
        a.setStatus("PENDING");
        a.setStage(null);
        a.setFromConfirmed(false);
        a.setToConfirmed(false);
        a.setActiveFlag(false);
        a.setSchool(Util.hasText(g.getSchool()) ? g.getSchool() : Constants.SCHOOL);
        a.setCampus(Constants.isValidCampus(g.getCampus()) ? g.getCampus() : "HANGKONG");
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        try {
            mongo.insert(a, "appoint");
        } catch (DuplicateKeyException e) {
            throw BizException.conflict("你已对该物品发起过预约，请等待对方处理");
        }

        // 物品预约记 APPOINT 行为（只记发起方）
        BehaviorEvent ev = new BehaviorEvent();
        ev.setUserId(cu.getId());
        ev.setType(Constants.BEHAVIOR_APPOINT);
        ev.setGoodsId(goodsId);
        ev.setSchool(a.getSchool());
        ev.setCampus(a.getCampus());
        remote.recordBehavior(ev);

        noticeService.notifyUser(a.getToUserId().toHexString(), Constants.NOTICE_APPOINT, "有新的预约申请",
                cu.getNickname() + " 想预约你发布的《" + g.getTitle() + "》，约定时间：" + Util.fmt(a.getAppointTime())
                        + "，地点：" + pickup + "，请及时处理。",
                Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
        return toVO(a, cu.getId(), null, null);
    }

    /** 服务预约：POST /appoint/service（不记行为） */
    public AppointVO createService(ServiceAppointRequest req, CurrentUser cu) {
        cu.requireRealNameUser();
        if (req == null || !Util.hasText(req.getServiceId()) || !ObjectId.isValid(req.getServiceId().trim())) {
            throw BizException.badRequest("请选择要预约的服务项目");
        }
        ServiceItemBrief s = remote.service(req.getServiceId().trim());
        if (s == null) {
            throw BizException.notFound("服务项目不存在");
        }
        MerchantBrief m = remote.merchant(s.getMerchantId());
        if (!"ON".equals(s.getStatus()) || Boolean.TRUE.equals(s.getForcedOff())
                || m == null || !Constants.MERCHANT_APPROVED.equals(m.getStatus())) {
            throw BizException.conflict("该服务项目当前暂不可预约");
        }
        LocalDateTime now = DateTimeUtil.now();
        if (req.getAppointTime() == null) {
            throw BizException.badRequest("请选择预约时间");
        }
        if (!req.getAppointTime().isAfter(now)) {
            throw BizException.badRequest("预约时间必须晚于当前时间");
        }
        String pickup = Util.trim(req.getPickupPlace());
        if (pickup == null || pickup.isEmpty() || pickup.length() > 50) {
            throw BizException.badRequest("请填写服务地点（不超过 50 字）");
        }
        String remark = Util.trim(req.getRemark());
        if (remark != null && remark.length() > 200) {
            throw BizException.badRequest("备注不能超过 200 字");
        }
        if (m.getUserId() != null && m.getUserId().equals(cu.getId())) {
            throw BizException.badRequest("不能预约自己发布的服务");
        }

        Appoint a = new Appoint();
        a.setFromUserId(new ObjectId(cu.getId()));
        a.setToUserId(new ObjectId(m.getUserId()));
        a.setServiceId(new ObjectId(s.getId()));
        a.setMerchantId(new ObjectId(m.getId()));
        a.setLockGoodsIds(new ArrayList<>());
        Appoint.TargetSnapshot ts = new Appoint.TargetSnapshot();
        ts.setTitle(s.getName());
        ts.setCover("");
        ts.setPrice(s.getPrice());
        a.setTargetSnapshot(ts);
        a.setTradeMode("SERVICE");
        a.setAppointTime(req.getAppointTime());
        a.setPickupPlace(pickup);
        a.setRemark(hasTextOrNull(remark));
        a.setStatus("PENDING");
        a.setStage(null);
        a.setFromConfirmed(false);
        a.setToConfirmed(false);
        a.setActiveFlag(false);
        a.setSchool(Constants.isValidCampus(s.getSchool()) ? s.getSchool() : Constants.SCHOOL);
        a.setCampus(Constants.isValidCampus(s.getCampus()) ? s.getCampus() : m.getCampus());
        if (!Constants.isValidCampus(a.getCampus())) {
            a.setCampus("HANGKONG");
        }
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        mongo.insert(a, "appoint");

        noticeService.notifyUser(m.getUserId(), Constants.NOTICE_APPOINT, "有新的服务预约",
                cu.getNickname() + " 预约了你的服务「" + s.getName() + "」，约定时间：" + Util.fmt(a.getAppointTime())
                        + "，地点：" + pickup + "，请及时处理。",
                Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
        return toVO(a, cu.getId(), null, null);
    }

    // ------------------------------------------------------------ 查询

    public AppointVO detail(String id, CurrentUser cu) {
        Appoint a = requireAppoint(id);
        if (!cu.isAdmin() && !isParticipant(a, cu)) {
            throw BizException.forbidden("无权查看该预约");
        }
        return toVO(a, cu.getId(), null, null);
    }

    public AppointVO.FulfillmentVO fulfillment(String id, CurrentUser cu) {
        Appoint a = requireAppoint(id);
        if (!cu.isAdmin() && !isParticipant(a, cu)) {
            throw BizException.forbidden("无权查看该预约");
        }
        return buildFulfillment(a);
    }

    public PageResult<AppointVO> my(CurrentUser cu, String side, String kind, String status, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        ObjectId me = new ObjectId(cu.getId());
        List<Criteria> ands = new ArrayList<>();
        if ("from".equals(side)) {
            ands.add(Criteria.where("fromUserId").is(me));
        } else if ("to".equals(side)) {
            ands.add(Criteria.where("toUserId").is(me));
        } else {
            ands.add(new Criteria().orOperator(Criteria.where("fromUserId").is(me), Criteria.where("toUserId").is(me)));
        }
        if ("goods".equals(kind)) {
            ands.add(Criteria.where("goodsId").ne(null));
        } else if ("service".equals(kind)) {
            ands.add(Criteria.where("serviceId").ne(null));
        }
        if (Util.hasText(status)) {
            if (!STATUSES.contains(status.trim())) {
                throw BizException.badRequest("预约状态不正确");
            }
            ands.add(Criteria.where("status").is(status.trim()));
        }
        Criteria c = ands.size() == 1 ? ands.get(0) : new Criteria().andOperator(ands.toArray(new Criteria[0]));
        long total = mongo.count(Query.query(c), Appoint.class, "appoint");
        List<Appoint> list = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Appoint.class, "appoint");
        Set<String> userIds = new HashSet<>();
        for (Appoint a : list) {
            if (a.getFromUserId() != null) {
                userIds.add(a.getFromUserId().toHexString());
            }
            if (a.getToUserId() != null) {
                userIds.add(a.getToUserId().toHexString());
            }
        }
        Map<String, UserBrief> userMap = new HashMap<>(remote.users(userIds));
        Map<String, MerchantBrief> merchantMap = new HashMap<>();
        List<AppointVO> out = new ArrayList<>();
        for (Appoint a : list) {
            out.add(toVO(a, cu.getId(), userMap, merchantMap));
        }
        return PageResult.of(out, total, p, s);
    }

    // ------------------------------------------------------------ 接收方：确认 / 拒绝

    public AppointVO confirm(String id, CurrentUser cu) {
        Appoint a = requireAppoint(id);
        if (!isTo(a, cu)) {
            throw BizException.forbidden("只有接收方可以确认预约");
        }
        if (!"PENDING".equals(a.getStatus())) {
            throw BizException.conflict("当前状态不能确认");
        }
        List<ObjectId> lockIds = a.getLockGoodsIds() == null ? List.of() : a.getLockGoodsIds();
        // 预检查：锁定物品必须仍在售
        for (ObjectId gid : lockIds) {
            GoodsBrief g = remote.goods(gid.toHexString());
            if (g == null || !Constants.GOODS_ON_SALE.equals(g.getStatus())) {
                throw BizException.conflict("物品已被其他预约占用或已下架");
            }
        }
        LocalDateTime now = DateTimeUtil.now();
        a.setStatus("CONFIRMED");
        a.setActiveFlag(true);
        if ("RENT".equals(a.getTradeMode())) {
            a.setStage("HANDOVER");
        }
        a.setUpdatedAt(now);
        try {
            mongo.save(a, "appoint");
        } catch (DuplicateKeyException e) {
            throw BizException.conflict("物品已被其他预约占用");
        }
        // 锁定物品 ON_SALE → RESERVED；任一失败则回滚
        List<ObjectId> locked = new ArrayList<>();
        try {
            for (ObjectId gid : lockIds) {
                remote.changeGoodsStatus(gid.toHexString(), Constants.GOODS_RESERVED);
                locked.add(gid);
            }
        } catch (Exception e) {
            for (ObjectId gid : locked) {
                remote.releaseGoodsQuietly(gid.toHexString(), Constants.GOODS_ON_SALE);
            }
            a.setStatus("PENDING");
            a.setActiveFlag(false);
            a.setStage(null);
            a.setUpdatedAt(now);
            mongo.save(a, "appoint");
            if (e instanceof BizException be) {
                if (be.getCode() == ErrorCode.CONFLICT) {
                    throw BizException.conflict("物品已被其他预约占用");
                }
                throw be;
            }
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
        }
        // 同一物品其余 PENDING 申请自动取消（SYSTEM）
        cancelOtherPending(a, lockIds, now);
        noticeService.notifyUser(a.getFromUserId().toHexString(), Constants.NOTICE_APPOINT, "预约已确认",
                "你预约的「" + titleOf(a) + "」已被确认，约定时间：" + Util.fmt(a.getAppointTime())
                        + "，地点：" + a.getPickupPlace() + "。请按时前往。",
                Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
        return toVO(a, cu.getId(), null, null);
    }

    private void cancelOtherPending(Appoint confirmed, List<ObjectId> lockIds, LocalDateTime now) {
        if (lockIds.isEmpty()) {
            return;
        }
        List<Appoint> others = mongo.find(Query.query(Criteria.where("status").is("PENDING")
                .and("_id").ne(confirmed.getId())
                .and("lockGoodsIds").in(lockIds)), Appoint.class, "appoint");
        for (Appoint o : others) {
            o.setStatus("CANCELLED");
            o.setCancelledBy(null);
            o.setCancelledByRole("SYSTEM");
            o.setCancelReason("物品已被他人预约");
            o.setCancelledAt(now);
            o.setUpdatedAt(now);
            mongo.save(o, "appoint");
            noticeService.notifyUser(o.getFromUserId().toHexString(), Constants.NOTICE_APPOINT, "预约已自动取消",
                    "你申请预约的「" + titleOf(o) + "」已被他人预约，本次申请已自动取消。",
                    Constants.BIZ_APPOINT, o.getId().toHexString(), o.getSchool(), o.getCampus());
        }
    }

    public AppointVO reject(String id, AppointActionRequest req, CurrentUser cu) {
        Appoint a = requireAppoint(id);
        if (!isTo(a, cu)) {
            throw BizException.forbidden("只有接收方可以拒绝预约");
        }
        if (!"PENDING".equals(a.getStatus())) {
            throw BizException.conflict("当前状态不能拒绝");
        }
        boolean isService = a.getServiceId() != null;
        String reason = req == null ? null : Util.trim(req.getReason());
        if (isService && (reason == null || reason.isEmpty())) {
            throw BizException.badRequest("拒绝服务预约时请填写拒绝原因");
        }
        if (reason == null || reason.isEmpty()) {
            reason = "对方拒绝了预约";
        }
        if (reason.length() > 200) {
            throw BizException.badRequest("拒绝原因不能超过 200 字");
        }
        String reply = req == null ? null : Util.trim(req.getReply());
        if (Util.hasText(reply)) {
            if (reply.length() > 200) {
                throw BizException.badRequest("处理说明不能超过 200 字");
            }
            a.setReply(reply);
        }
        LocalDateTime now = DateTimeUtil.now();
        a.setStatus("CANCELLED");
        a.setCancelledBy(new ObjectId(cu.getId()));
        a.setCancelledByRole("TO");
        a.setCancelReason(reason);
        a.setCancelledAt(now);
        a.setUpdatedAt(now);
        mongo.save(a, "appoint");
        noticeService.notifyUser(a.getFromUserId().toHexString(), Constants.NOTICE_APPOINT, "预约被拒绝",
                "你预约的「" + titleOf(a) + "」被对方拒绝，原因：" + reason
                        + (Util.hasText(reply) ? "（说明：" + reply + "）" : "") + "。",
                Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
        return toVO(a, cu.getId(), null, null);
    }

    // ------------------------------------------------------------ 双方：取消

    public AppointVO cancel(String id, AppointActionRequest req, CurrentUser cu) {
        Appoint a = requireAppoint(id);
        if (!isParticipant(a, cu)) {
            throw BizException.forbidden("无权取消该预约");
        }
        if (!"PENDING".equals(a.getStatus()) && !"CONFIRMED".equals(a.getStatus())) {
            throw BizException.conflict("当前状态不能取消");
        }
        if ("CONFIRMED".equals(a.getStatus()) && "RENT".equals(a.getTradeMode())
                && a.getStage() != null && !"HANDOVER".equals(a.getStage())) {
            throw BizException.conflict("租赁已进入使用阶段，不能取消");
        }
        String reason = req == null ? null : Util.trim(req.getReason());
        if (reason == null || reason.isEmpty()) {
            throw BizException.badRequest("请填写取消原因");
        }
        if (reason.length() > 200) {
            throw BizException.badRequest("取消原因不能超过 200 字");
        }
        boolean wasConfirmed = "CONFIRMED".equals(a.getStatus());
        LocalDateTime now = DateTimeUtil.now();
        a.setStatus("CANCELLED");
        a.setCancelledBy(new ObjectId(cu.getId()));
        a.setCancelledByRole(isFrom(a, cu) ? "FROM" : "TO");
        a.setCancelReason(reason);
        a.setCancelledAt(now);
        a.setActiveFlag(false);
        a.setUpdatedAt(now);
        mongo.save(a, "appoint");
        if (wasConfirmed && a.getLockGoodsIds() != null) {
            for (ObjectId gid : a.getLockGoodsIds()) {
                remote.releaseGoodsQuietly(gid.toHexString(), Constants.GOODS_ON_SALE);
            }
        }
        String otherId = isFrom(a, cu) ? a.getToUserId().toHexString() : a.getFromUserId().toHexString();
        noticeService.notifyUser(otherId, Constants.NOTICE_APPOINT, "预约已取消",
                "对方取消了预约「" + titleOf(a) + "」，原因：" + reason + "。",
                Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
        return toVO(a, cu.getId(), null, null);
    }

    // ------------------------------------------------------------ 双方：改期（提议 → 同意 / 拒绝）

    public AppointVO reschedule(String id, AppointActionRequest req, CurrentUser cu) {
        Appoint a = requireAppoint(id);
        if (!isParticipant(a, cu)) {
            throw BizException.forbidden("无权操作该预约");
        }
        if (!"PENDING".equals(a.getStatus()) && !"CONFIRMED".equals(a.getStatus())) {
            throw BizException.conflict("当前状态不能改期");
        }
        if ("RENT".equals(a.getTradeMode()) && ("IN_USE".equals(a.getStage()) || "RETURNING".equals(a.getStage()))) {
            throw BizException.conflict("租赁使用中不能改期");
        }
        if (a.getReschedule() != null && "PENDING".equals(a.getReschedule().getStatus())) {
            throw BizException.conflict("已有待处理的改期提议，请等待对方回应");
        }
        if (req == null || req.getTime() == null) {
            throw BizException.badRequest("请选择新的预约时间");
        }
        LocalDateTime now = DateTimeUtil.now();
        if (!req.getTime().isAfter(now)) {
            throw BizException.badRequest("新的预约时间必须晚于当前时间");
        }
        if (a.getRentEndAt() != null && !req.getTime().isBefore(a.getRentEndAt())) {
            throw BizException.badRequest("新的预约时间必须早于归还时间");
        }
        String place = Util.trim(req.getPlace());
        if (place != null && place.length() > 50) {
            throw BizException.badRequest("新的地点不能超过 50 字");
        }
        Appoint.Reschedule r = new Appoint.Reschedule();
        r.setProposedTime(req.getTime());
        r.setProposedPlace(hasTextOrNull(place));
        r.setProposedBy(new ObjectId(cu.getId()));
        r.setStatus("PENDING");
        r.setProposedAt(now);
        a.setReschedule(r);
        a.setUpdatedAt(now);
        mongo.save(a, "appoint");
        String otherId = isFrom(a, cu) ? a.getToUserId().toHexString() : a.getFromUserId().toHexString();
        noticeService.notifyUser(otherId, Constants.NOTICE_APPOINT, "对方发起了改期提议",
                "对方希望把「" + titleOf(a) + "」的约定时间改为 " + Util.fmt(req.getTime())
                        + (Util.hasText(place) ? "，地点：" + place : "") + "，请到预约详情处理。",
                Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
        return toVO(a, cu.getId(), null, null);
    }

    public AppointVO respondReschedule(String id, AppointActionRequest req, CurrentUser cu) {
        Appoint a = requireAppoint(id);
        if (!isParticipant(a, cu)) {
            throw BizException.forbidden("无权操作该预约");
        }
        Appoint.Reschedule r = a.getReschedule();
        if (r == null || !"PENDING".equals(r.getStatus())) {
            throw BizException.conflict("没有待处理的改期提议");
        }
        if (r.getProposedBy() != null && r.getProposedBy().toHexString().equals(cu.getId())) {
            throw BizException.forbidden("只有对方可以回应该改期提议");
        }
        if (!"PENDING".equals(a.getStatus()) && !"CONFIRMED".equals(a.getStatus())) {
            throw BizException.conflict("当前预约状态不能处理改期");
        }
        if (req == null || req.getAccept() == null) {
            throw BizException.badRequest("请选择同意或拒绝改期");
        }
        LocalDateTime now = DateTimeUtil.now();
        if (req.getAccept()) {
            if (a.getOriginalAppointTime() == null) {
                a.setOriginalAppointTime(a.getAppointTime());
            }
            a.setAppointTime(r.getProposedTime());
            if (Util.hasText(r.getProposedPlace())) {
                a.setPickupPlace(r.getProposedPlace());
            }
            r.setStatus("ACCEPTED");
        } else {
            r.setStatus("REJECTED");
        }
        r.setRespondedAt(now);
        a.setUpdatedAt(now);
        mongo.save(a, "appoint");
        String proposer = r.getProposedBy() == null ? null : r.getProposedBy().toHexString();
        noticeService.notifyUser(proposer, Constants.NOTICE_APPOINT,
                req.getAccept() ? "对方同意了改期" : "对方拒绝了改期",
                req.getAccept()
                        ? "「" + titleOf(a) + "」的约定时间已改为 " + Util.fmt(a.getAppointTime()) + "。"
                        : "对方拒绝了「" + titleOf(a) + "」的改期提议，原约定时间不变。",
                Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
        return toVO(a, cu.getId(), null, null);
    }

    // ------------------------------------------------------------ 双方：履约确认（按 tradeMode 与 stage 分步）

    public AppointVO complete(String id, AppointActionRequest req, CurrentUser cu) {
        Appoint a = requireAppoint(id);
        if (!isParticipant(a, cu)) {
            throw BizException.forbidden("无权操作该预约");
        }
        if (!"CONFIRMED".equals(a.getStatus())) {
            throw BizException.conflict("仅已确认的预约可以确认完成");
        }
        LocalDateTime now = DateTimeUtil.now();
        boolean from = isFrom(a, cu);
        if (req != null) {
            String note = Util.trim(req.getNote());
            // 租赁归还阶段前端单独传 returnNote（归还情况），并入 note 一起保存
            String returnNote = Util.trim(req.getReturnNote());
            if (Util.hasText(returnNote)) {
                note = Util.hasText(note) ? returnNote + "；" + note : returnNote;
            }
            if (Util.hasText(note)) {
                if (note.length() > 200) {
                    throw BizException.badRequest("说明不能超过 200 字");
                }
                a.setNote(note);
            }
            String reply = Util.trim(req.getReply());
            if (Util.hasText(reply)) {
                if (reply.length() > 200) {
                    throw BizException.badRequest("回复不能超过 200 字");
                }
                a.setReply(reply);
            }
            if (req.getDeliveredAt() != null) {
                a.setDeliveredAt(req.getDeliveredAt());
            }
        }
        // 服务预约：服务商完成时带的说明（前端传 note）同时写入 reply，作为“商家回复”展示
        if (a.getServiceId() != null && isTo(a, cu) && !Util.hasText(a.getReply()) && Util.hasText(a.getNote())) {
            a.setReply(a.getNote());
        }

        if ("RENT".equals(a.getTradeMode()) && a.getStage() != null) {
            switch (a.getStage()) {
                case "HANDOVER" -> {
                    if (Boolean.TRUE.equals(from ? a.getFromConfirmed() : a.getToConfirmed())) {
                        throw BizException.conflict("你已确认交付，等待对方确认");
                    }
                    if (from) {
                        a.setFromConfirmed(true);
                        a.setFromConfirmedAt(now);
                    } else {
                        a.setToConfirmed(true);
                        a.setToConfirmedAt(now);
                    }
                    boolean both = Boolean.TRUE.equals(a.getFromConfirmed()) && Boolean.TRUE.equals(a.getToConfirmed());
                    a.setUpdatedAt(now);
                    if (both) {
                        a.setStage("IN_USE");
                        if (a.getDeliveredAt() == null) {
                            a.setDeliveredAt(now);
                        }
                        mongo.save(a, "appoint");
                        for (String uid : List.of(a.getFromUserId().toHexString(), a.getToUserId().toHexString())) {
                            noticeService.notifyUser(uid, Constants.NOTICE_APPOINT, "双方已确认交付",
                                    "「" + titleOf(a) + "」已进入使用中，归还时请双方确认归还。",
                                    Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
                        }
                    } else {
                        mongo.save(a, "appoint");
                        noticeService.notifyUser(otherId(a, cu), Constants.NOTICE_APPOINT, "对方已确认交付",
                                "对方已确认交付「" + titleOf(a) + "」，请你确认交付。",
                                Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
                    }
                }
                case "IN_USE" -> {
                    if (from) {
                        a.setReturnFromConfirmed(true);
                    } else {
                        a.setReturnToConfirmed(true);
                    }
                    a.setStage("RETURNING");
                    a.setUpdatedAt(now);
                    mongo.save(a, "appoint");
                    noticeService.notifyUser(otherId(a, cu), Constants.NOTICE_APPOINT, "对方发起了归还",
                            "对方已发起归还「" + titleOf(a) + "」，请你确认归还。",
                            Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
                }
                case "RETURNING" -> {
                    boolean mine = Boolean.TRUE.equals(from ? a.getReturnFromConfirmed() : a.getReturnToConfirmed());
                    if (mine) {
                        throw BizException.conflict("你已确认归还，等待对方确认");
                    }
                    if (from) {
                        a.setReturnFromConfirmed(true);
                    } else {
                        a.setReturnToConfirmed(true);
                    }
                    boolean both = Boolean.TRUE.equals(a.getReturnFromConfirmed()) && Boolean.TRUE.equals(a.getReturnToConfirmed());
                    if (both) {
                        finish(a, now, true);
                    } else {
                        a.setUpdatedAt(now);
                        mongo.save(a, "appoint");
                        noticeService.notifyUser(otherId(a, cu), Constants.NOTICE_APPOINT, "对方已确认归还",
                                "对方已确认归还「" + titleOf(a) + "」，请你确认归还。",
                                Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
                    }
                }
                default -> throw BizException.conflict("当前阶段不能执行该操作");
            }
            return toVO(a, cu.getId(), null, null);
        }

        // 非租赁（SELL / EXCHANGE / DONATE / SERVICE）：双方各自确认完成
        if (Boolean.TRUE.equals(from ? a.getFromConfirmed() : a.getToConfirmed())) {
            throw BizException.conflict("你已确认完成，等待对方确认");
        }
        if (from) {
            a.setFromConfirmed(true);
            a.setFromConfirmedAt(now);
        } else {
            a.setToConfirmed(true);
            a.setToConfirmedAt(now);
        }
        boolean both = Boolean.TRUE.equals(a.getFromConfirmed()) && Boolean.TRUE.equals(a.getToConfirmed());
        if (both) {
            finish(a, now, false);
        } else {
            a.setUpdatedAt(now);
            mongo.save(a, "appoint");
            noticeService.notifyUser(otherId(a, cu), Constants.NOTICE_APPOINT, "对方已确认完成",
                    "对方已确认完成「" + titleOf(a) + "」，请你确认完成。",
                    Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
        }
        return toVO(a, cu.getId(), null, null);
    }

    /** 履约完成：写 fulfilledAt / evaluateDeadline，物品置 COMPLETED，记 COMPLETE 行为，推送评价提醒 */
    private void finish(Appoint a, LocalDateTime now, boolean rentFinished) {
        boolean isService = a.getServiceId() != null;
        a.setStatus("COMPLETED");
        a.setActiveFlag(false);
        if (rentFinished) {
            a.setReturnedAt(now);
        }
        a.setFulfilledAt(now);
        a.setEvaluateDeadline(now.plusDays(7));
        if (a.getDeliveredAt() == null) {
            a.setDeliveredAt(now);
        }
        a.setUpdatedAt(now);
        mongo.save(a, "appoint");

        if (!isService) {
            if (a.getLockGoodsIds() != null) {
                for (ObjectId gid : a.getLockGoodsIds()) {
                    try {
                        remote.changeGoodsStatus(gid.toHexString(), Constants.GOODS_COMPLETED);
                    } catch (Exception e) {
                        log.warn("同步物品完成状态失败 goodsId={}: {}", gid, e.getMessage());
                    }
                }
            }
            // COMPLETE 行为只记发起方（需求方）
            BehaviorEvent ev = new BehaviorEvent();
            ev.setUserId(a.getFromUserId().toHexString());
            ev.setType(Constants.BEHAVIOR_COMPLETE);
            ev.setGoodsId(Util.hex(a.getGoodsId()));
            ev.setSchool(a.getSchool());
            ev.setCampus(a.getCampus());
            remote.recordBehavior(ev);
        }

        String deadline = Util.fmt(a.getEvaluateDeadline());
        if (isService) {
            noticeService.notifyUser(a.getFromUserId().toHexString(), Constants.NOTICE_EVALUATE, "服务已完成，快去评价吧",
                    "你预约的服务「" + titleOf(a) + "」已完成，请在 " + deadline + " 前完成评价。",
                    Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
            noticeService.notifyUser(a.getToUserId().toHexString(), Constants.NOTICE_APPOINT, "服务预约已完成",
                    "「" + titleOf(a) + "」已完成，感谢你的服务。",
                    Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
        } else {
            for (ObjectId uid : List.of(a.getFromUserId(), a.getToUserId())) {
                noticeService.notifyUser(uid.toHexString(), Constants.NOTICE_EVALUATE, "预约已完成，快去评价吧",
                        "「" + titleOf(a) + "」已完成，请在 " + deadline + " 前完成评价。",
                        Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
            }
        }
    }

    // ------------------------------------------------------------ 过期失效（定时任务调用）

    public void expireOverdue() {
        LocalDateTime now = DateTimeUtil.now();
        // PENDING 超过约定时间未确认 → EXPIRED（不占坑、不动物品）
        List<Appoint> pending = mongo.find(Query.query(Criteria.where("status").is("PENDING")
                .and("appointTime").lt(now)), Appoint.class, "appoint");
        for (Appoint a : pending) {
            a.setStatus("EXPIRED");
            a.setCancelledByRole("SYSTEM");
            a.setCancelReason("超过约定时间未确认，自动失效");
            a.setCancelledAt(now);
            a.setUpdatedAt(now);
            mongo.save(a, "appoint");
            noticeService.notifyUser(a.getFromUserId().toHexString(), Constants.NOTICE_APPOINT, "预约已过期",
                    "你申请预约的「" + titleOf(a) + "」超过约定时间未确认，已自动失效。",
                    Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
        }
        // CONFIRMED 超过约定时间 24 小时未履约（非 RENT 或 RENT 的 HANDOVER 阶段）→ EXPIRED 并释放物品
        LocalDateTime cutoff = now.minusHours(24);
        List<Appoint> confirmed = mongo.find(Query.query(Criteria.where("status").is("CONFIRMED")
                .and("appointTime").lt(cutoff)
                .orOperator(Criteria.where("tradeMode").ne("RENT"), Criteria.where("stage").is("HANDOVER"))),
                Appoint.class, "appoint");
        for (Appoint a : confirmed) {
            a.setStatus("EXPIRED");
            a.setActiveFlag(false);
            a.setCancelledByRole("SYSTEM");
            a.setCancelReason("超过约定时间 24 小时未履约，自动失效");
            a.setCancelledAt(now);
            a.setUpdatedAt(now);
            mongo.save(a, "appoint");
            if (a.getLockGoodsIds() != null) {
                for (ObjectId gid : a.getLockGoodsIds()) {
                    remote.releaseGoodsQuietly(gid.toHexString(), Constants.GOODS_ON_SALE);
                }
            }
            for (ObjectId uid : List.of(a.getFromUserId(), a.getToUserId())) {
                noticeService.notifyUser(uid.toHexString(), Constants.NOTICE_APPOINT, "预约已自动失效",
                        "「" + titleOf(a) + "」超过约定时间 24 小时未履约，已自动失效。",
                        Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
            }
        }
        if (!pending.isEmpty() || !confirmed.isEmpty()) {
            log.info("预约过期处理: PENDING 过期 {} 条, CONFIRMED 过期 {} 条", pending.size(), confirmed.size());
        }
    }

    // ------------------------------------------------------------ 内部接口（供物品服务 / 管理服务调用）

    /** 物品是否有进行中的预约（PENDING 或 CONFIRMED） */
    public boolean hasActiveAppoint(String goodsId) {
        if (!ObjectId.isValid(goodsId)) {
            return false;
        }
        ObjectId gid = new ObjectId(goodsId);
        return mongo.exists(Query.query(Criteria.where("status").in("PENDING", "CONFIRMED")
                .orOperator(Criteria.where("goodsId").is(gid), Criteria.where("lockGoodsIds").is(gid))), "appoint");
    }

    /** 管理员强制下架物品：联动取消该物品所有进行中的预约并通知双方 */
    public void cancelByGoods(CancelByGoodsRequest req) {
        if (req == null || !ObjectId.isValid(req.getGoodsId())) {
            return;
        }
        ObjectId gid = new ObjectId(req.getGoodsId());
        String reason = Util.truncate(Util.hasText(req.getReason()) ? req.getReason().trim() : "物品已被管理员下架", 200);
        LocalDateTime now = DateTimeUtil.now();
        ObjectId adminId = Util.oid(req.getAdminId());
        List<Appoint> list = mongo.find(Query.query(Criteria.where("status").in("PENDING", "CONFIRMED")
                .orOperator(Criteria.where("goodsId").is(gid), Criteria.where("lockGoodsIds").is(gid))), Appoint.class, "appoint");
        for (Appoint a : list) {
            boolean wasConfirmed = "CONFIRMED".equals(a.getStatus());
            a.setStatus("CANCELLED");
            a.setActiveFlag(false);
            a.setCancelledBy(adminId);
            a.setCancelledByRole("ADMIN");
            a.setCancelReason(reason);
            a.setCancelledAt(now);
            a.setUpdatedAt(now);
            mongo.save(a, "appoint");
            if (wasConfirmed && a.getLockGoodsIds() != null) {
                for (ObjectId id : a.getLockGoodsIds()) {
                    if (!id.equals(gid)) {
                        remote.releaseGoodsQuietly(id.toHexString(), Constants.GOODS_ON_SALE);
                    }
                }
            }
            for (ObjectId uid : List.of(a.getFromUserId(), a.getToUserId())) {
                noticeService.notifyUser(uid.toHexString(), Constants.NOTICE_APPOINT, "预约已被取消",
                        "由于「" + titleOf(a) + "」对应的物品已被管理员下架，本次预约已取消。原因：" + reason + "。",
                        Constants.BIZ_APPOINT, a.getId().toHexString(), a.getSchool(), a.getCampus());
            }
        }
    }

    // ------------------------------------------------------------ 转换与工具

    public Appoint requireAppoint(String id) {
        if (!ObjectId.isValid(id)) {
            throw BizException.notFound("预约不存在");
        }
        Appoint a = mongo.findById(new ObjectId(id), Appoint.class, "appoint");
        if (a == null) {
            throw BizException.notFound("预约不存在");
        }
        return a;
    }

    private boolean isFrom(Appoint a, CurrentUser cu) {
        return a.getFromUserId() != null && a.getFromUserId().toHexString().equals(cu.getId());
    }

    private boolean isTo(Appoint a, CurrentUser cu) {
        return a.getToUserId() != null && a.getToUserId().toHexString().equals(cu.getId());
    }

    private boolean isParticipant(Appoint a, CurrentUser cu) {
        return isFrom(a, cu) || isTo(a, cu);
    }

    private String otherId(Appoint a, CurrentUser cu) {
        return isFrom(a, cu) ? a.getToUserId().toHexString() : a.getFromUserId().toHexString();
    }

    private static String titleOf(Appoint a) {
        if (a.getTargetSnapshot() != null && Util.hasText(a.getTargetSnapshot().getTitle())) {
            return a.getTargetSnapshot().getTitle();
        }
        return "预约";
    }

    private static String hasTextOrNull(String s) {
        return Util.hasText(s) ? s.trim() : null;
    }

    private AppointVO toVO(Appoint a, String viewerId, Map<String, UserBrief> userMap, Map<String, MerchantBrief> merchantMap) {
        AppointVO v = new AppointVO();
        v.setId(Util.hex(a.getId()));
        v.setFromUserId(Util.hex(a.getFromUserId()));
        v.setToUserId(Util.hex(a.getToUserId()));
        v.setGoodsId(Util.hex(a.getGoodsId()));
        v.setServiceId(Util.hex(a.getServiceId()));
        v.setMerchantId(Util.hex(a.getMerchantId()));
        List<String> lockIds = new ArrayList<>();
        if (a.getLockGoodsIds() != null) {
            for (ObjectId id : a.getLockGoodsIds()) {
                lockIds.add(id.toHexString());
            }
        }
        v.setLockGoodsIds(lockIds);
        if (a.getTargetSnapshot() != null) {
            AppointVO.TargetSnapshotVO ts = new AppointVO.TargetSnapshotVO();
            ts.setTitle(a.getTargetSnapshot().getTitle());
            ts.setCover(a.getTargetSnapshot().getCover() == null ? "" : a.getTargetSnapshot().getCover());
            ts.setPrice(Util.num(a.getTargetSnapshot().getPrice()));
            ts.setRent(Util.num(a.getTargetSnapshot().getRent()));
            ts.setRentUnit(a.getTargetSnapshot().getRentUnit());
            ts.setDeposit(Util.num(a.getTargetSnapshot().getDeposit()));
            v.setTargetSnapshot(ts);
        }
        v.setTradeMode(a.getTradeMode());
        v.setAppointTime(a.getAppointTime());
        v.setOriginalAppointTime(a.getOriginalAppointTime());
        v.setRentEndAt(a.getRentEndAt());
        v.setPickupPlace(a.getPickupPlace());
        v.setRemark(a.getRemark());
        v.setExchangeGoodsId(Util.hex(a.getExchangeGoodsId()));
        v.setExchangeItemDesc(a.getExchangeItemDesc());
        v.setPriceDiff(Util.num(a.getPriceDiff()));
        v.setDonateTo(a.getDonateTo());
        v.setStatus(a.getStatus());
        v.setStage(a.getStage());
        v.setFromConfirmed(a.getFromConfirmed());
        v.setToConfirmed(a.getToConfirmed());
        v.setReturnFromConfirmed(a.getReturnFromConfirmed());
        v.setReturnToConfirmed(a.getReturnToConfirmed());
        v.setReturnedAt(a.getReturnedAt());
        v.setFulfilledAt(a.getFulfilledAt());
        v.setEvaluateDeadline(a.getEvaluateDeadline());
        v.setCancelReason(a.getCancelReason());
        v.setCancelledBy(Util.hex(a.getCancelledBy()));
        v.setCancelledByRole(a.getCancelledByRole());
        v.setCancelledAt(a.getCancelledAt());
        if (a.getReschedule() != null) {
            AppointVO.RescheduleVO r = new AppointVO.RescheduleVO();
            r.setProposedTime(a.getReschedule().getProposedTime());
            r.setProposedPlace(a.getReschedule().getProposedPlace());
            r.setPlace(a.getReschedule().getProposedPlace());
            r.setProposedBy(Util.hex(a.getReschedule().getProposedBy()));
            r.setStatus(a.getReschedule().getStatus());
            r.setProposedAt(a.getReschedule().getProposedAt());
            r.setRespondedAt(a.getReschedule().getRespondedAt());
            v.setReschedule(r);
        }
        v.setCreatedAt(a.getCreatedAt());
        v.setUpdatedAt(a.getUpdatedAt());

        // 展示字段
        boolean isService = a.getServiceId() != null;
        v.setKind(isService ? "service" : "goods");
        v.setIsService(isService);
        String snapTitle = a.getTargetSnapshot() == null ? null : a.getTargetSnapshot().getTitle();
        if (isService) {
            v.setServiceName(snapTitle);
        } else {
            v.setGoodsTitle(snapTitle);
        }
        String from = Util.hex(a.getFromUserId());
        String to = Util.hex(a.getToUserId());
        String otherId = viewerId != null && viewerId.equals(from) ? to : (viewerId != null && viewerId.equals(to) ? from : to);
        UserBrief other = resolveUser(otherId, userMap);
        v.setOther(other == null ? null : other.getNickname());
        if (isService && a.getMerchantId() != null) {
            String mid = a.getMerchantId().toHexString();
            MerchantBrief m = merchantMap != null ? merchantMap.get(mid) : null;
            if (m == null) {
                m = remote.merchant(mid);
                if (m != null && merchantMap != null) {
                    merchantMap.put(mid, m);
                }
            }
            v.setMerchantName(m == null ? null : m.getName());
        }
        v.setReply(a.getReply());
        v.setChatSessionId(Util.sessionId(from, to));
        v.setFulfillment(buildFulfillment(a));
        return v;
    }

    private UserBrief resolveUser(String userId, Map<String, UserBrief> userMap) {
        if (userId == null) {
            return null;
        }
        if (userMap != null && userMap.containsKey(userId)) {
            return userMap.get(userId);
        }
        UserBrief u = remote.user(userId);
        if (u != null && userMap != null) {
            userMap.put(userId, u);
        }
        return u;
    }

    private AppointVO.FulfillmentVO buildFulfillment(Appoint a) {
        AppointVO.FulfillmentVO f = new AppointVO.FulfillmentVO();
        f.setTradeMode(a.getTradeMode());
        f.setDeliveredAt(a.getDeliveredAt());
        f.setNote(a.getNote());
        f.setReturnedAt(a.getReturnedAt());
        f.setFulfilledAt(a.getFulfilledAt());
        f.setEvaluateDeadline(a.getEvaluateDeadline());
        f.setExchangeGoodsId(Util.hex(a.getExchangeGoodsId()));
        f.setExchangeItemDesc(a.getExchangeItemDesc());
        f.setPriceDiff(Util.num(a.getPriceDiff()));
        f.setDonateTo(a.getDonateTo());
        f.setReply(a.getReply());
        if (a.getExchangeSnapshot() != null) {
            AppointVO.ExchangeSnapshotVO es = new AppointVO.ExchangeSnapshotVO();
            es.setGoodsId(Util.hex(a.getExchangeSnapshot().getGoodsId()));
            es.setTitle(a.getExchangeSnapshot().getTitle());
            es.setCover(a.getExchangeSnapshot().getCover());
            f.setExchangeSnapshot(es);
        }
        return f;
    }
}
