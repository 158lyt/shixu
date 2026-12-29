package com.shixu.admin.service;

import com.shixu.admin.dto.AdminRequests;
import com.shixu.admin.dto.MerchantVO;
import com.shixu.admin.dto.ReportVO;
import com.shixu.admin.dto.ServiceItemVO;
import com.shixu.admin.entity.AdminReport;
import com.shixu.admin.feign.FeignCaller;
import com.shixu.admin.feign.GoodsAdminClient;
import com.shixu.admin.feign.MerchantAdminClient;
import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.GoodsAuditItem;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.ServiceItemBrief;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 管理端内容治理：物品审核 / 强制下架、服务商审核与停业整顿、服务项目强制下架、举报处理与联动处罚 */
@Service
public class AdminContentService {

    private static final Set<String> REPORT_STATUSES = Set.of("PENDING", "RESOLVED", "DISMISSED");
    private static final Set<String> REPORT_TARGETS = Set.of("GOODS", "USER", "MERCHANT", "EVALUATE", "CHAT", "APPOINT");
    private static final Set<String> PUNISH_ACTIONS = Set.of("NONE", "WARN", "LIMITED", "BANNED", "OFFLINE_GOODS", "SUSPEND_MERCHANT");
    private static final Map<String, String> PUNISH_LABELS = Map.of(
            "NONE", "无", "WARN", "警告", "LIMITED", "限制账号", "BANNED", "封禁账号",
            "OFFLINE_GOODS", "下架物品", "SUSPEND_MERCHANT", "服务商停业");

    private final MongoTemplate mongo;
    private final GoodsAdminClient goodsClient;
    private final MerchantAdminClient merchantClient;
    private final FeignCaller feignCaller;
    private final OperLogService operLogService;
    private final NoticePusher noticePusher;

    public AdminContentService(MongoTemplate mongo, GoodsAdminClient goodsClient, MerchantAdminClient merchantClient,
                               FeignCaller feignCaller, OperLogService operLogService, NoticePusher noticePusher) {
        this.mongo = mongo;
        this.goodsClient = goodsClient;
        this.merchantClient = merchantClient;
        this.feignCaller = feignCaller;
        this.operLogService = operLogService;
        this.noticePusher = noticePusher;
    }

    // ------------------------------------------------------------ 物品审核

    public List<GoodsAuditItem> goodsAuditList(String status) {
        return feignCaller.call(() -> goodsClient.auditList(status));
    }

    public GoodsBrief goodsAudit(String id, AdminRequests.GoodsAuditRequest req, CurrentUser cu) {
        String target = req == null || req.getStatus() == null ? null : req.getStatus().trim();
        if (!"ON_SALE".equals(target) && !"REJECTED".equals(target)) {
            throw BizException.badRequest("审核结果只能是 ON_SALE 或 REJECTED");
        }
        String reason = req.getReason() == null ? "" : req.getReason().trim();
        if (reason.length() > 200) {
            throw BizException.badRequest("原因不能超过 200 字");
        }
        Map<String, Object> body = new HashMap<>();
        body.put("status", target);
        body.put("reason", reason);
        body.put("adminId", cu.getId());
        GoodsBrief g = feignCaller.call(() -> goodsClient.audit(id, body));
        String title = g == null ? "" : g.getTitle();
        operLogService.log(cu, "AUDIT_GOODS", "GOODS", id, "ON_SALE".equals(target)
                ? "审核通过物品《" + title + "》"
                : "驳回物品《" + title + "》，原因：" + (reason.isEmpty() ? "审核未通过" : reason));
        return g;
    }

    public GoodsBrief goodsOffline(String id, AdminRequests.OfflineRequest req, CurrentUser cu) {
        String reason = req == null || req.getReason() == null ? "" : req.getReason().trim();
        if (reason.isEmpty()) {
            throw BizException.badRequest("请填写强制下架原因");
        }
        if (reason.length() > 200) {
            throw BizException.badRequest("原因不能超过 200 字");
        }
        Map<String, Object> body = new HashMap<>();
        body.put("reason", reason);
        body.put("adminId", cu.getId());
        GoodsBrief g = feignCaller.call(() -> goodsClient.offline(id, body));
        String title = g == null ? "" : g.getTitle();
        operLogService.log(cu, "OFFLINE_GOODS", "GOODS", id, "强制下架物品《" + title + "》，原因：" + reason);
        return g;
    }

    // ------------------------------------------------------------ 服务商管理

    public PageResult<MerchantVO> merchantList(String status, String keyword, Integer page, Integer size) {
        return feignCaller.call(() -> merchantClient.list(status, keyword, page, size));
    }

    public MerchantBrief merchantAudit(String id, AdminRequests.MerchantAuditRequest req, CurrentUser cu) {
        String target = req == null || req.getStatus() == null ? null : req.getStatus().trim();
        if (!"APPROVED".equals(target) && !"REJECTED".equals(target) && !"SUSPENDED".equals(target)) {
            throw BizException.badRequest("审核结果只能是 APPROVED / REJECTED / SUSPENDED");
        }
        String remark = req.getRemark() == null ? "" : req.getRemark().trim();
        if (remark.length() > 200) {
            throw BizException.badRequest("备注或原因不能超过 200 字");
        }
        MerchantBrief before = feignCaller.call(() -> merchantClient.merchant(id));
        if (before == null) {
            throw BizException.notFound("服务商不存在");
        }
        String cur = before.getStatus();
        String action;
        if ("PENDING".equals(cur) && ("APPROVED".equals(target) || "REJECTED".equals(target))) {
            action = "AUDIT_MERCHANT";
        } else if ("APPROVED".equals(cur) && "SUSPENDED".equals(target)) {
            action = "SUSPEND_MERCHANT";
        } else if ("SUSPENDED".equals(cur) && "APPROVED".equals(target)) {
            action = "RESTORE_MERCHANT";
        } else {
            throw BizException.conflict("当前状态不允许该操作");
        }
        Map<String, Object> body = new HashMap<>();
        body.put("status", target);
        body.put("remark", remark);
        body.put("adminId", cu.getId());
        MerchantBrief after = feignCaller.call(() -> merchantClient.audit(id, body));
        String name = before.getName();
        String userId = before.getUserId();
        switch (action) {
            case "AUDIT_MERCHANT" -> {
                if ("APPROVED".equals(target)) {
                    noticePusher.toUser(userId, "入驻审核通过", "你的入驻申请已通过审核，账号已切换为服务商身份，快去上架服务项目吧。", null, null);
                    operLogService.log(cu, action, "MERCHANT", id, "通过入驻申请：" + name);
                } else {
                    noticePusher.toUser(userId, "入驻审核未通过", "你的入驻申请未通过审核" + (remark.isEmpty() ? "。" : "，原因：" + remark + "。"), null, null);
                    operLogService.log(cu, action, "MERCHANT", id, "驳回入驻申请：" + name + (remark.isEmpty() ? "" : "，原因：" + remark));
                }
            }
            case "SUSPEND_MERCHANT" -> {
                noticePusher.toUser(userId, "店铺已被停业整顿", "你的店铺已被停业整顿" + (remark.isEmpty() ? "。" : "，原因：" + remark + "。") + "名下上架的服务项目已全部下架。", null, null);
                operLogService.log(cu, action, "MERCHANT", id, "停业整顿：" + name + (remark.isEmpty() ? "" : "，原因：" + remark));
            }
            default -> {
                noticePusher.toUser(userId, "店铺已恢复营业", "你的店铺已恢复营业，可自行重新上架服务项目。", null, null);
                operLogService.log(cu, action, "MERCHANT", id, "恢复营业：" + name);
            }
        }
        return after;
    }

    public List<ServiceItemVO> merchantServices(String merchantId) {
        return feignCaller.call(() -> merchantClient.merchantServices(merchantId));
    }

    public List<ServiceItemVO> allServices() {
        return feignCaller.call(merchantClient::allServices);
    }

    public ServiceItemVO serviceStatus(String id, AdminRequests.ServiceStatusRequest req, CurrentUser cu) {
        String status = req == null || req.getStatus() == null ? null : req.getStatus().trim();
        if (!"ON".equals(status) && !"OFF".equals(status)) {
            throw BizException.badRequest("服务项目状态只能是 ON 或 OFF");
        }
        String reason = req.getReason() == null ? "" : req.getReason().trim();
        if (reason.length() > 200) {
            throw BizException.badRequest("原因不能超过 200 字");
        }
        ServiceItemBrief before = null;
        try {
            before = feignCaller.call(() -> merchantClient.service(id));
        } catch (Exception ignored) {
            // 仅用于日志名称，取不到不影响操作
        }
        Map<String, Object> body = new HashMap<>();
        body.put("status", status);
        body.put("reason", reason);
        body.put("adminId", cu.getId());
        ServiceItemVO item = feignCaller.call(() -> merchantClient.serviceStatus(id, body));
        if ("OFF".equals(status)) {
            String name = before == null ? "" : before.getName();
            operLogService.log(cu, "OFFLINE_SERVICE", "SERVICE_ITEM", id,
                    "强制下架服务项目「" + name + "」，原因：" + (reason.isEmpty() ? "管理员下架" : reason));
        }
        return item;
    }

    // ------------------------------------------------------------ 举报处理

    public PageResult<ReportVO> reportList(String status, String targetType, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        List<Criteria> ands = new ArrayList<>();
        if (hasText(status)) {
            if (!REPORT_STATUSES.contains(status.trim())) {
                throw BizException.badRequest("举报状态不正确");
            }
            ands.add(Criteria.where("status").is(status.trim()));
        }
        if (hasText(targetType)) {
            if (!REPORT_TARGETS.contains(targetType.trim())) {
                throw BizException.badRequest("举报对象类型不正确");
            }
            ands.add(Criteria.where("targetType").is(targetType.trim()));
        }
        Criteria c = ands.isEmpty() ? new Criteria() : new Criteria().andOperator(ands.toArray(new Criteria[0]));
        long total = mongo.count(Query.query(c), AdminReport.class, "report");
        List<AdminReport> list = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), AdminReport.class, "report");
        List<ReportVO> out = new ArrayList<>();
        for (AdminReport r : list) {
            out.add(toReportVO(r));
        }
        return PageResult.of(out, total, p, s);
    }

    /**
     * 处理举报：写 handlerId、handleResult、punishAction、handledAt；punishAction 非 NONE 时联动处罚；
     * 推 SYSTEM 通知给举报人（bizType = REPORT）；写 oper_log（HANDLE_REPORT）。
     */
    public ReportVO reportHandle(String id, AdminRequests.ReportHandleRequest req, CurrentUser cu) {
        if (!ObjectId.isValid(id)) {
            throw BizException.notFound("举报不存在");
        }
        AdminReport r = mongo.findById(new ObjectId(id), AdminReport.class, "report");
        if (r == null) {
            throw BizException.notFound("举报不存在");
        }
        String action = req == null || req.getAction() == null ? null : req.getAction().trim();
        if (!"RESOLVED".equals(action) && !"DISMISSED".equals(action)) {
            throw BizException.badRequest("处理结果只能是 RESOLVED 或 DISMISSED");
        }
        String result = req.getResult() == null ? "" : req.getResult().trim();
        if (result.isEmpty() || result.length() > 200) {
            throw BizException.badRequest("请填写处理结果（不超过 200 字）");
        }
        String punish = req.getPunishAction() == null || req.getPunishAction().isBlank()
                ? "NONE" : req.getPunishAction().trim();
        if (!PUNISH_ACTIONS.contains(punish)) {
            throw BizException.badRequest("处罚动作不正确");
        }
        if (!"PENDING".equals(r.getStatus())) {
            throw BizException.conflict("该举报已处理，不能重复处理");
        }
        LocalDateTime now = DateTimeUtil.now();
        String ownerId = hex(r.getTargetOwnerId());
        switch (punish) {
            case "WARN" -> {
                if (ownerId != null) {
                    noticePusher.toUser(ownerId, "违规警告", "管理员核实了你被举报的内容并发出警告：" + result + "。请遵守平台规则。", null, null);
                }
            }
            case "LIMITED", "BANNED" -> {
                if (ownerId == null) {
                    throw BizException.badRequest("无法确定被处罚用户");
                }
                Document owner = mongo.findById(r.getTargetOwnerId(), Document.class, "user");
                if (owner == null) {
                    throw BizException.badRequest("被处罚用户不存在");
                }
                if (Constants.ROLE_ADMIN.equals(owner.getString("role"))) {
                    throw BizException.badRequest("不能处罚管理员账号");
                }
                String reason = truncate("举报核实：" + result, 200);
                mongo.updateFirst(Query.query(Criteria.where("_id").is(r.getTargetOwnerId())),
                        new Update().set("status", punish)
                                .set("statusReason", reason)
                                .set("statusUpdatedBy", new ObjectId(cu.getId()))
                                .set("statusUpdatedAt", now)
                                .set("updatedAt", now), "user");
                noticePusher.toUser(ownerId, "LIMITED".equals(punish) ? "账号已被限制" : "账号已被封禁",
                        "因举报核实，你的账号已被" + ("LIMITED".equals(punish) ? "限制" : "封禁") + "，原因：" + reason + "。", null, null);
            }
            case "OFFLINE_GOODS" -> {
                if (!"GOODS".equals(r.getTargetType())) {
                    throw BizException.badRequest("只有举报物品时才能执行下架物品");
                }
                Map<String, Object> body = new HashMap<>();
                body.put("reason", truncate("举报处理：" + result, 200));
                body.put("adminId", cu.getId());
                feignCaller.call(() -> goodsClient.offline(hex(r.getTargetId()), body));
            }
            case "SUSPEND_MERCHANT" -> {
                if (!"MERCHANT".equals(r.getTargetType())) {
                    throw BizException.badRequest("只有举报服务商时才能执行服务商停业");
                }
                Map<String, Object> body = new HashMap<>();
                body.put("status", "SUSPENDED");
                body.put("remark", truncate("举报处理：" + result, 200));
                body.put("adminId", cu.getId());
                feignCaller.call(() -> merchantClient.audit(hex(r.getTargetId()), body));
            }
            default -> {
                // NONE：只记录处理结果，不处罚
            }
        }
        r.setStatus(action);
        r.setHandlerId(new ObjectId(cu.getId()));
        r.setHandleResult(result);
        r.setPunishAction(punish);
        r.setHandledAt(now);
        mongo.save(r, "report");

        noticePusher.toUser(hex(r.getReporterId()), "举报处理结果",
                "你提交的举报已处理，处理结果：" + result + "。"
                        + ("NONE".equals(punish) ? "" : "处罚措施：" + PUNISH_LABELS.getOrDefault(punish, punish) + "。"),
                Constants.BIZ_REPORT, id);
        operLogService.log(cu, "HANDLE_REPORT", "REPORT", id,
                "处理举报（" + r.getTargetType() + "）：" + action + "，结果：" + result
                        + "，处罚：" + PUNISH_LABELS.getOrDefault(punish, punish));
        return toReportVO(r);
    }

    private ReportVO toReportVO(AdminReport r) {
        ReportVO v = new ReportVO();
        v.setId(hex(r.getId()));
        v.setReporterId(hex(r.getReporterId()));
        if (r.getReporterId() != null) {
            Document reporter = mongo.findById(r.getReporterId(), Document.class, "user");
            v.setReporter(reporter == null ? null : reporter.getString("nickname"));
        }
        v.setTargetType(r.getTargetType());
        v.setTargetId(hex(r.getTargetId()));
        AdminReport.TargetSnapshot snap = r.getTargetSnapshot();
        if (snap != null) {
            ReportVO.TargetSnapshotVO t = new ReportVO.TargetSnapshotVO();
            t.setTitle(snap.getTitle());
            t.setExcerpt(snap.getExcerpt());
            t.setImage(snap.getImage());
            v.setTargetSnapshot(t);
            v.setTargetTitle(snap.getTitle());
        }
        v.setTargetName(hasText(r.getTargetName()) ? r.getTargetName() : (snap == null ? null : snap.getTitle()));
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

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static String hex(ObjectId id) {
        return id == null ? null : id.toHexString();
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }
}
