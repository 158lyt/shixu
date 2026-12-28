package com.shixu.merchant.service;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.ServiceItemBrief;
import com.shixu.merchant.dto.AdminAuditRequest;
import com.shixu.merchant.dto.ServiceItemRequest;
import com.shixu.merchant.dto.ServiceItemVO;
import com.shixu.merchant.entity.Merchant;
import com.shixu.merchant.entity.ServiceItem;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 服务项目：学生端上架列表、服务商增改与上下架、经营统计、管理端强制下架 */
@Service
public class ServiceItemService {

    public static final Set<String> CATEGORIES = Set.of("MOVING", "REPAIR", "CLEANING", "RECYCLE", "OTHER");
    public static final Set<String> RANGES = Set.of("day", "week", "month", "all");
    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("MM-dd");

    private final MongoTemplate mongo;
    private final MerchantService merchantService;

    public ServiceItemService(MongoTemplate mongo, MerchantService merchantService) {
        this.mongo = mongo;
        this.merchantService = merchantService;
    }

    // ------------------------------------------------------------ 学生端（公开）

    /** 上架（ON）且所属服务商为 APPROVED 的服务项目分页 */
    public PageResult<ServiceItemVO> online(String category, String campus, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        if (hasText(category) && !CATEGORIES.contains(category.trim())) {
            throw BizException.badRequest("服务分类不正确");
        }
        if (hasText(campus) && !Constants.isValidCampus(campus.trim())) {
            throw BizException.badRequest("校区不正确");
        }
        List<Merchant> approved = mongo.find(Query.query(Criteria.where("status").is(Constants.MERCHANT_APPROVED)),
                Merchant.class, "merchant");
        Map<ObjectId, String> merchantNames = new HashMap<>();
        for (Merchant m : approved) {
            merchantNames.put(m.getId(), m.getName());
        }
        if (merchantNames.isEmpty()) {
            return PageResult.of(List.of(), 0, p, s);
        }
        List<Criteria> ands = new ArrayList<>();
        ands.add(Criteria.where("status").is("ON"));
        ands.add(Criteria.where("merchantId").in(merchantNames.keySet()));
        ands.add(Criteria.where("forcedOff").ne(true));
        if (hasText(category)) {
            ands.add(Criteria.where("category").is(category.trim()));
        }
        if (hasText(campus)) {
            ands.add(Criteria.where("campus").is(campus.trim()));
        }
        Criteria c = new Criteria().andOperator(ands.toArray(new Criteria[0]));
        long total = mongo.count(Query.query(c), ServiceItem.class, "service_item");
        List<ServiceItem> list = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), ServiceItem.class, "service_item");
        List<ServiceItemVO> out = new ArrayList<>();
        for (ServiceItem it : list) {
            out.add(ServiceItemVO.from(it, merchantNames.get(it.getMerchantId())));
        }
        return PageResult.of(out, total, p, s);
    }

    // ------------------------------------------------------------ 服务商端

    /** 我的全部服务项目（含已下架） */
    public PageResult<ServiceItemVO> merchantServices(CurrentUser cu, Integer page, Integer size) {
        cu.requireMerchant();
        Merchant m = merchantService.findByUserRaw(new ObjectId(cu.getId()));
        if (m == null) {
            throw BizException.forbidden("请先提交入驻申请");
        }
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        Criteria c = Criteria.where("merchantId").is(m.getId());
        long total = mongo.count(Query.query(c), ServiceItem.class, "service_item");
        List<ServiceItem> list = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), ServiceItem.class, "service_item");
        List<ServiceItemVO> out = new ArrayList<>();
        for (ServiceItem it : list) {
            out.add(ServiceItemVO.from(it, m.getName()));
        }
        return PageResult.of(out, total, p, s);
    }

    public ServiceItemVO create(ServiceItemRequest req, CurrentUser cu) {
        cu.requireMerchant();
        Merchant m = requireApprovedStore(cu, "新增服务项目");
        ServiceItem it = new ServiceItem();
        applyRequest(it, req, m);
        LocalDateTime now = DateTimeUtil.now();
        it.setMerchantId(m.getId());
        it.setSchool(Constants.SCHOOL);
        it.setStatus("ON");
        it.setForcedOff(false);
        it.setOfflineReason("");
        it.setCreatedAt(now);
        it.setUpdatedAt(now);
        mongo.insert(it, "service_item");
        return ServiceItemVO.from(it, m.getName());
    }

    public ServiceItemVO update(String id, ServiceItemRequest req, CurrentUser cu) {
        cu.requireMerchant();
        Merchant m = requireApprovedStore(cu, "编辑服务项目");
        ServiceItem it = requireItem(id);
        if (!m.getId().equals(it.getMerchantId())) {
            throw BizException.forbidden("无权操作该服务项目");
        }
        applyRequest(it, req, m);
        it.setUpdatedAt(DateTimeUtil.now());
        mongo.save(it, "service_item");
        return ServiceItemVO.from(it, m.getName());
    }

    public ServiceItemVO setStatus(String id, String status, CurrentUser cu) {
        cu.requireMerchant();
        if (!"ON".equals(status) && !"OFF".equals(status)) {
            throw BizException.badRequest("服务项目状态只能是 ON 或 OFF");
        }
        Merchant m = requireApprovedStore(cu, "调整服务项目状态");
        ServiceItem it = requireItem(id);
        if (!m.getId().equals(it.getMerchantId())) {
            throw BizException.forbidden("无权操作该服务项目");
        }
        if ("ON".equals(status) && Boolean.TRUE.equals(it.getForcedOff())) {
            throw BizException.conflict("管理员已下架，不能自行上架");
        }
        it.setStatus(status);
        it.setUpdatedAt(DateTimeUtil.now());
        mongo.save(it, "service_item");
        return ServiceItemVO.from(it, m.getName());
    }

    /** 经营统计：range = day / week / month / all */
    public Map<String, Object> stats(String range, CurrentUser cu) {
        cu.requireMerchant();
        Merchant m = merchantService.findByUserRaw(new ObjectId(cu.getId()));
        if (m == null) {
            throw BizException.forbidden("请先提交入驻申请");
        }
        String r = hasText(range) ? range.trim() : "all";
        if (!RANGES.contains(r)) {
            throw BizException.badRequest("统计范围只能是 day / week / month / all");
        }
        LocalDateTime now = DateTimeUtil.now();
        LocalDate today = now.toLocalDate();
        LocalDateTime start = switch (r) {
            case "day" -> today.atStartOfDay();
            case "week" -> today.minusDays(6).atStartOfDay();
            case "month" -> today.minusDays(29).atStartOfDay();
            default -> null;
        };
        List<Document> all = mongo.find(Query.query(Criteria.where("merchantId").is(m.getId())), Document.class, "appoint");
        int total = 0;
        int done = 0;
        int cancelled = 0;
        Map<String, Integer> hotCount = new HashMap<>();
        Map<String, Integer> dayCount = new HashMap<>();
        for (Document d : all) {
            LocalDateTime created = asDateTime(d.get("createdAt"));
            if (created == null) {
                continue;
            }
            String dayKey = DateTimeUtil.day(created);
            dayCount.merge(dayKey, 1, Integer::sum);
            if (start != null && created.isBefore(start)) {
                continue;
            }
            total++;
            String status = d.getString("status");
            if ("COMPLETED".equals(status)) {
                done++;
            } else if ("CANCELLED".equals(status) || "EXPIRED".equals(status)) {
                cancelled++;
            }
            ObjectId sid = d.getObjectId("serviceId");
            if (sid != null) {
                hotCount.merge(sid.toHexString(), 1, Integer::sum);
            }
        }
        // 热门服务项目 Top5
        List<Map<String, Object>> hot = new ArrayList<>();
        if (!hotCount.isEmpty()) {
            Map<ObjectId, String> names = new HashMap<>();
            for (Document d : mongo.find(Query.query(Criteria.where("merchantId").is(m.getId())), Document.class, "service_item")) {
                names.put(d.getObjectId("_id"), d.getString("name"));
            }
            List<Map.Entry<String, Integer>> entries = new ArrayList<>(hotCount.entrySet());
            entries.sort((a, b) -> b.getValue() - a.getValue());
            for (int i = 0; i < entries.size() && i < 5; i++) {
                Map.Entry<String, Integer> e = entries.get(i);
                Map<String, Object> item = new LinkedHashMap<>();
                String name = names.get(new ObjectId(e.getKey()));
                item.put("name", name == null ? "未知服务" : name);
                item.put("count", e.getValue());
                hot.add(item);
            }
        }
        // 近 7 天每日预约量
        List<Map<String, Object>> weekly = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("label", DAY_LABEL.format(d));
            item.put("count", dayCount.getOrDefault(d.toString(), 0));
            weekly.add(item);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("range", r);
        res.put("total", total);
        res.put("done", done);
        res.put("cancelled", cancelled);
        res.put("avg", m.getAvgScore() == null ? 0 : m.getAvgScore());
        res.put("hot", hot);
        res.put("weekly", weekly);
        return res;
    }

    // ------------------------------------------------------------ 内部接口（Feign）

    public ServiceItemBrief brief(String id) {
        if (!ObjectId.isValid(id)) {
            return null;
        }
        ServiceItem it = mongo.findById(new ObjectId(id), ServiceItem.class, "service_item");
        if (it == null) {
            return null;
        }
        Merchant m = mongo.findById(it.getMerchantId(), Merchant.class, "merchant");
        return toBrief(it, m == null ? null : m.getName());
    }

    public List<ServiceItemBrief> briefBatch(List<String> ids) {
        Set<ObjectId> oids = new LinkedHashSet<>();
        if (ids != null) {
            for (String s : ids) {
                if (s != null && ObjectId.isValid(s.trim())) {
                    oids.add(new ObjectId(s.trim()));
                }
            }
        }
        List<ServiceItemBrief> out = new ArrayList<>();
        if (oids.isEmpty()) {
            return out;
        }
        List<ServiceItem> list = mongo.find(Query.query(Criteria.where("_id").in(oids)), ServiceItem.class, "service_item");
        Map<ObjectId, String> names = merchantNames(list.stream().map(ServiceItem::getMerchantId).toList());
        for (ServiceItem it : list) {
            out.add(toBrief(it, names.get(it.getMerchantId())));
        }
        return out;
    }

    // ------------------------------------------------------------ 管理端内部接口

    public List<ServiceItemVO> adminMerchantServices(String merchantId) {
        if (!ObjectId.isValid(merchantId)) {
            throw BizException.notFound("服务商不存在");
        }
        Merchant m = mongo.findById(new ObjectId(merchantId), Merchant.class, "merchant");
        if (m == null) {
            throw BizException.notFound("服务商不存在");
        }
        List<ServiceItem> list = mongo.find(Query.query(Criteria.where("merchantId").is(m.getId()))
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"))), ServiceItem.class, "service_item");
        List<ServiceItemVO> out = new ArrayList<>();
        for (ServiceItem it : list) {
            out.add(ServiceItemVO.from(it, m.getName()));
        }
        return out;
    }

    /** 全部服务商的服务项目数组（含已下架，带 merchantName），供内容审核页“服务项目”页签使用 */
    public List<ServiceItemVO> adminAllServices() {
        List<ServiceItem> list = mongo.find(Query.query(new Criteria())
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"))), ServiceItem.class, "service_item");
        Map<ObjectId, String> names = merchantNames(list.stream().map(ServiceItem::getMerchantId).toList());
        List<ServiceItemVO> out = new ArrayList<>();
        for (ServiceItem it : list) {
            out.add(ServiceItemVO.from(it, names.get(it.getMerchantId())));
        }
        return out;
    }

    /** 管理员强制下架 / 恢复服务项目：OFF → forcedOff=true 写 offlineReason；ON → forcedOff=false 清 offlineReason */
    public ServiceItemVO adminSetStatus(String id, AdminAuditRequest req) {
        String status = req == null || req.getStatus() == null ? null : req.getStatus().trim();
        if (!"ON".equals(status) && !"OFF".equals(status)) {
            throw BizException.badRequest("服务项目状态只能是 ON 或 OFF");
        }
        ServiceItem it = requireItem(id);
        LocalDateTime now = DateTimeUtil.now();
        if ("OFF".equals(status)) {
            String reason = req.getReason() != null && !req.getReason().isBlank() ? req.getReason().trim() : "管理员下架";
            it.setStatus("OFF");
            it.setForcedOff(true);
            it.setOfflineReason(reason.length() > 200 ? reason.substring(0, 200) : reason);
        } else {
            it.setStatus("ON");
            it.setForcedOff(false);
            it.setOfflineReason(null);
        }
        it.setUpdatedAt(now);
        mongo.save(it, "service_item");
        Merchant m = mongo.findById(it.getMerchantId(), Merchant.class, "merchant");
        return ServiceItemVO.from(it, m == null ? null : m.getName());
    }

    // ------------------------------------------------------------ 工具

    private Merchant requireApprovedStore(CurrentUser cu, String action) {
        Merchant m = merchantService.findByUserRaw(new ObjectId(cu.getId()));
        if (m == null) {
            throw BizException.forbidden("请先提交入驻申请");
        }
        if (!Constants.MERCHANT_APPROVED.equals(m.getStatus())) {
            throw BizException.forbidden("店铺未通过审核或已停业整顿，暂不能" + action);
        }
        return m;
    }

    private ServiceItem requireItem(String id) {
        if (!ObjectId.isValid(id)) {
            throw BizException.notFound("服务项目不存在");
        }
        ServiceItem it = mongo.findById(new ObjectId(id), ServiceItem.class, "service_item");
        if (it == null) {
            throw BizException.notFound("服务项目不存在");
        }
        return it;
    }

    private void applyRequest(ServiceItem it, ServiceItemRequest req, Merchant m) {
        if (req == null) {
            throw BizException.badRequest("请求参数不能为空");
        }
        String category = trim(req.getCategory());
        if (category == null || !CATEGORIES.contains(category)) {
            throw BizException.badRequest("服务分类不正确");
        }
        String name = trim(req.getName());
        if (name == null || name.length() < 2 || name.length() > 30) {
            throw BizException.badRequest("服务名称长度需为 2–30 字");
        }
        String description = trim(req.getDescription());
        if (description == null || description.isEmpty() || description.length() > 300) {
            throw BizException.badRequest("服务描述需为 1–300 字");
        }
        if (req.getPrice() == null || req.getPrice() <= 0) {
            throw BizException.badRequest("服务价格必须大于 0");
        }
        String location = trim(req.getLocation());
        if (location == null || location.isEmpty() || location.length() > 50) {
            throw BizException.badRequest("请填写服务地点（不超过 50 字）");
        }
        String campus = hasText(req.getCampus()) ? req.getCampus().trim() : m.getCampus();
        if (!Constants.isValidCampus(campus)) {
            throw BizException.badRequest("校区不正确");
        }
        it.setCategory(category);
        it.setName(name);
        it.setDescription(description);
        it.setPrice(req.getPrice());
        it.setLocation(location);
        it.setCampus(campus);
    }

    private Map<ObjectId, String> merchantNames(Collection<ObjectId> ids) {
        Map<ObjectId, String> map = new HashMap<>();
        Set<ObjectId> set = new LinkedHashSet<>(ids);
        if (set.isEmpty()) {
            return map;
        }
        for (Merchant m : mongo.find(Query.query(Criteria.where("_id").in(set)), Merchant.class, "merchant")) {
            map.put(m.getId(), m.getName());
        }
        return map;
    }

    private static LocalDateTime asDateTime(Object v) {
        if (v instanceof java.util.Date d) {
            return LocalDateTime.ofInstant(d.toInstant(), DateTimeUtil.ZONE);
        }
        if (v instanceof LocalDateTime l) {
            return l;
        }
        return null;
    }

    private ServiceItemBrief toBrief(ServiceItem it, String merchantName) {
        ServiceItemBrief b = new ServiceItemBrief();
        b.setId(hex(it.getId()));
        b.setMerchantId(hex(it.getMerchantId()));
        b.setMerchantName(merchantName);
        b.setCategory(it.getCategory());
        b.setName(it.getName());
        b.setDescription(it.getDescription());
        b.setPrice(it.getPrice());
        b.setLocation(it.getLocation());
        b.setCampus(it.getCampus());
        b.setSchool(it.getSchool());
        b.setStatus(it.getStatus());
        b.setForcedOff(it.getForcedOff());
        b.setOfflineReason(it.getOfflineReason());
        b.setCreatedAt(it.getCreatedAt());
        b.setUpdatedAt(it.getUpdatedAt());
        return b;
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
