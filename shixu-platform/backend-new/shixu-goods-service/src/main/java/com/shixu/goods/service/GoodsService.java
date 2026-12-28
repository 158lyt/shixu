package com.shixu.goods.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.BehaviorEvent;
import com.shixu.common.dto.CancelByGoodsRequest;
import com.shixu.common.dto.GoodsAuditItem;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.common.dto.NoticeCreateRequest;
import com.shixu.common.dto.UserBrief;
import com.shixu.goods.dto.GoodsDetailVO;
import com.shixu.goods.dto.GoodsItemVO;
import com.shixu.goods.dto.GoodsRequest;
import com.shixu.goods.entity.Goods;
import com.shixu.goods.feign.BehaviorGateway;
import com.shixu.goods.feign.SocialGateway;
import com.shixu.goods.feign.UserDirectory;
import com.shixu.goods.repository.CollectRepository;
import com.shixu.goods.repository.GoodsRepository;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationExpression;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/** 闲置物品：列表检索、详情、发布/编辑、上下架、我的发布、同类推荐与内部/管理端接口 */
@Slf4j
@Service
public class GoodsService {

    public static final Set<String> CATEGORIES = Set.of("TEXTBOOK", "ELECTRONICS", "DAILY", "SPORTS", "BEAUTY", "FURNITURE");
    public static final Set<String> CONDITIONS = Set.of("BRAND_NEW", "LIKE_NEW", "SLIGHT_WEAR", "WELL_USED");
    public static final Set<String> TRADE_MODES = Set.of("SELL", "RENT", "EXCHANGE", "DONATE");
    public static final Set<String> RENT_UNITS = Set.of("DAY", "WEEK", "MONTH");
    public static final Set<String> GOODS_STATUSES = Set.of("PENDING", "ON_SALE", "RESERVED", "COMPLETED", "OFFLINE", "REJECTED");
    private static final Set<String> SORTS = Set.of("newest", "priceAsc", "priceDesc", "hot");
    private static final String HOT_CACHE_PREFIX = GoodsCacheService.PREFIX + "hot:";

    private final MongoTemplate mongo;
    private final GoodsRepository goodsRepository;
    private final CollectRepository collectRepository;
    private final SensitiveWordService sensitiveWordService;
    private final UserDirectory users;
    private final SocialGateway social;
    private final BehaviorGateway behaviors;
    private final GoodsCacheService cacheService;
    private final WantBuyService wantBuyService;
    private final GoodsAssembler assembler;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public GoodsService(MongoTemplate mongo, GoodsRepository goodsRepository, CollectRepository collectRepository,
                        SensitiveWordService sensitiveWordService, UserDirectory users, SocialGateway social,
                        BehaviorGateway behaviors, GoodsCacheService cacheService, WantBuyService wantBuyService,
                        GoodsAssembler assembler, StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.mongo = mongo;
        this.goodsRepository = goodsRepository;
        this.collectRepository = collectRepository;
        this.sensitiveWordService = sensitiveWordService;
        this.users = users;
        this.social = social;
        this.behaviors = behaviors;
        this.cacheService = cacheService;
        this.wantBuyService = wantBuyService;
        this.assembler = assembler;
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 列表（公开）

    public PageResult<GoodsItemVO> list(String keyword, String category, String campus, String building,
                                        String tradeMode, Double minPrice, Double maxPrice, String sort,
                                        Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        String sortKey = (sort == null || sort.isBlank()) ? "newest" : sort.trim();
        if (!SORTS.contains(sortKey)) {
            throw BizException.badRequest("排序方式不正确");
        }
        if (hasText(category) && !CATEGORIES.contains(category.trim())) {
            throw BizException.badRequest("分类不正确");
        }
        if (hasText(tradeMode) && !TRADE_MODES.contains(tradeMode.trim())) {
            throw BizException.badRequest("流转方式不正确");
        }
        if (hasText(campus) && !Constants.isValidCampus(campus.trim())) {
            throw BizException.badRequest("校区不正确");
        }
        if ((minPrice != null && minPrice < 0) || (maxPrice != null && maxPrice < 0)) {
            throw BizException.badRequest("价格区间不正确");
        }
        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            throw BizException.badRequest("最低价不能高于最高价");
        }

        String cacheKey = null;
        if ("hot".equals(sortKey)) {
            cacheKey = HOT_CACHE_PREFIX + Objects.hash(trimOrNull(keyword), trimOrNull(category), trimOrNull(campus),
                    trimOrNull(building), trimOrNull(tradeMode), minPrice, maxPrice, p, s);
            PageResult<GoodsItemVO> cached = readCache(cacheKey);
            if (cached != null) {
                return cached;
            }
        }

        Criteria criteria = buildListCriteria(keyword, category, campus, building, tradeMode, minPrice, maxPrice);
        long total = mongo.count(Query.query(criteria), Goods.class);
        PageResult<GoodsItemVO> result;
        if (total == 0) {
            result = PageResult.of(List.of(), 0, p, s);
        } else {
            int skip = p * s;
            List<Goods> list;
            if ("priceAsc".equals(sortKey) || "priceDesc".equals(sortKey)) {
                // 价格排序按“实际价格”：出租看 rent，其他看 price（与前端一致）
                Sort.Direction dir = "priceAsc".equals(sortKey) ? Sort.Direction.ASC : Sort.Direction.DESC;
                AggregationExpression effPrice = ctx -> new Document("$cond", Arrays.asList(
                        new Document("$eq", Arrays.asList("$tradeMode", "RENT")), "$rent", "$price"));
                Aggregation agg = Aggregation.newAggregation(
                        Aggregation.match(criteria),
                        Aggregation.addFields().addField("_effPrice").withValue(effPrice).build(),
                        Aggregation.sort(Sort.by(dir, "_effPrice").and(Sort.by(Sort.Direction.DESC, "_id"))),
                        Aggregation.skip(skip),
                        Aggregation.limit(s));
                list = mongo.aggregate(agg, "goods", Goods.class).getMappedResults();
            } else {
                Sort sortSpec = "hot".equals(sortKey)
                        ? Sort.by(Sort.Order.desc("collectCount"), Sort.Order.desc("viewCount"), Sort.Order.desc("createdAt"))
                        : Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"));
                list = mongo.find(Query.query(criteria).with(sortSpec).skip(skip).limit(s),
                        Goods.class);
            }
            result = PageResult.of(toItems(list), total, p, s);
        }
        if (cacheKey != null) {
            writeCache(cacheKey, result);
        }
        return result;
    }

    private Criteria buildListCriteria(String keyword, String category, String campus, String building,
                                       String tradeMode, Double minPrice, Double maxPrice) {
        List<Criteria> ands = new ArrayList<>();
        ands.add(Criteria.where("status").is(Constants.GOODS_ON_SALE));
        if (hasText(category)) {
            ands.add(Criteria.where("category").is(category.trim()));
        }
        if (hasText(campus)) {
            ands.add(Criteria.where("campus").is(campus.trim()));
        }
        if (hasText(building)) {
            ands.add(Criteria.where("building").is(building.trim()));
        }
        if (hasText(tradeMode)) {
            ands.add(Criteria.where("tradeMode").is(tradeMode.trim()));
        }
        if (hasText(keyword)) {
            String rx = Pattern.quote(keyword.trim());
            ands.add(new Criteria().orOperator(
                    Criteria.where("title").regex(rx, "i"),
                    Criteria.where("tags").regex(rx, "i")));
        }
        if (minPrice != null) {
            ands.add(new Criteria().orOperator(
                    Criteria.where("tradeMode").is("RENT").and("rent").gte(minPrice),
                    Criteria.where("tradeMode").ne("RENT").and("price").gte(minPrice)));
        }
        if (maxPrice != null) {
            ands.add(new Criteria().orOperator(
                    Criteria.where("tradeMode").is("RENT").and("rent").lte(maxPrice),
                    Criteria.where("tradeMode").ne("RENT").and("price").lte(maxPrice)));
        }
        return new Criteria().andOperator(ands.toArray(new Criteria[0]));
    }

    // ------------------------------------------------------------ 详情（公开，带 token 识别本人与收藏）

    public GoodsDetailVO detail(String id, CurrentUser cu) {
        Goods g = requireGoods(id);
        boolean owner = cu != null && g.getUserId() != null && cu.getId().equals(g.getUserId().toHexString());
        if (!owner && !Constants.GOODS_ON_SALE.equals(g.getStatus())) {
            throw BizException.notFound("物品不存在");
        }
        // 浏览量原子累加
        mongo.updateFirst(Query.query(Criteria.where("_id").is(g.getId())), new Update().inc("viewCount", 1), "goods");
        g.setViewCount((g.getViewCount() == null ? 0 : g.getViewCount()) + 1);

        boolean collected = false;
        if (cu != null) {
            collected = collectRepository.existsByUserIdAndGoodsId(new ObjectId(cu.getId()), g.getId());
            // 打开在售物品详情记 VIEW 行为（本人看自己的物品、非在售状态不记）
            if (!owner && Constants.GOODS_ON_SALE.equals(g.getStatus())) {
                BehaviorEvent ev = new BehaviorEvent();
                ev.setUserId(cu.getId());
                ev.setType(Constants.BEHAVIOR_VIEW);
                ev.setGoodsId(g.getId().toHexString());
                ev.setCategory(g.getCategory());
                ev.setDay(DateTimeUtil.today());
                ev.setSchool(g.getSchool());
                ev.setCampus(g.getCampus());
                behaviors.record(ev);
            }
        }
        return toDetail(g, cu, collected, owner);
    }

    // ------------------------------------------------------------ 发布 / 编辑 / 上下架（学生 + 实名 + 本人）

    public GoodsDetailVO create(GoodsRequest req, CurrentUser cu) {
        cu.requireRealNameUser();
        Goods g = new Goods();
        applyRequest(g, req, cu);
        LocalDateTime now = DateTimeUtil.now();
        g.setUserId(new ObjectId(cu.getId()));
        g.setSchool(Constants.SCHOOL);
        g.setViewCount(0);
        g.setCollectCount(0);
        g.setCreatedAt(now);
        g.setUpdatedAt(now);
        String hit = screenGoods(g);
        if (hit != null) {
            g.setStatus(Constants.GOODS_REJECTED);
            g.setAuditRemark(truncate("命中敏感词：" + hit, 200));
        } else {
            g.setStatus(Constants.GOODS_PENDING);
            g.setAuditRemark("");
        }
        g.setAuditedBy(null);
        g.setAuditedAt(null);
        goodsRepository.save(g);
        if (hit != null) {
            notifyPublisher(g, "物品发布未通过初筛",
                    "你发布的《" + g.getTitle() + "》包含敏感词，已直接驳回：" + hit + "。请修改后重新提交。", Constants.BIZ_GOODS);
        }
        cacheService.evictAll();
        return toDetail(g, cu, false, true);
    }

    public GoodsDetailVO update(String id, GoodsRequest req, CurrentUser cu) {
        cu.requireRealNameUser();
        Goods g = requireGoods(id);
        requireOwner(g, cu);
        if (Constants.GOODS_RESERVED.equals(g.getStatus()) || Constants.GOODS_COMPLETED.equals(g.getStatus())) {
            throw BizException.conflict("当前状态的物品不可编辑");
        }
        applyRequest(g, req, cu);
        String hit = screenGoods(g);
        if (hit != null) {
            g.setStatus(Constants.GOODS_REJECTED);
            g.setAuditRemark(truncate("命中敏感词：" + hit, 200));
        } else {
            g.setStatus(Constants.GOODS_PENDING);
            g.setAuditRemark("");
        }
        // 编辑后重新进入审核：清空审核字段
        g.setAuditedBy(null);
        g.setAuditedAt(null);
        g.setUpdatedAt(DateTimeUtil.now());
        goodsRepository.save(g);
        if (hit != null) {
            notifyPublisher(g, "物品修改后未通过初筛",
                    "你修改的《" + g.getTitle() + "》包含敏感词，已直接驳回：" + hit + "。请修改后重新提交。", Constants.BIZ_GOODS);
        }
        cacheService.evictAll();
        return toDetail(g, cu, null, true);
    }

    public GoodsDetailVO changeStatus(String id, String targetStatus, CurrentUser cu) {
        cu.requireRealNameUser();
        Goods g = requireGoods(id);
        requireOwner(g, cu);
        if (!Constants.GOODS_OFFLINE.equals(targetStatus) && !Constants.GOODS_ON_SALE.equals(targetStatus)) {
            throw BizException.badRequest("只支持上架或下架操作");
        }
        LocalDateTime now = DateTimeUtil.now();
        if (Constants.GOODS_OFFLINE.equals(targetStatus)) {
            if (!Constants.GOODS_ON_SALE.equals(g.getStatus())) {
                throw BizException.conflict("当前状态不能下架");
            }
            if (social.hasActiveAppoint(g.getId().toHexString())) {
                throw BizException.conflict("有进行中的预约，请先取消");
            }
            g.setStatus(Constants.GOODS_OFFLINE);
            g.setUpdatedAt(now);
            goodsRepository.save(g);
            cacheService.evictAll();
            return toDetail(g, cu, null, true);
        }
        // 重新上架：一律回到 PENDING 重新审核（清空审核字段、重新做敏感词初筛）
        if (!Constants.GOODS_OFFLINE.equals(g.getStatus())) {
            throw BizException.conflict("当前状态不能重新上架");
        }
        String hit = screenGoods(g);
        if (hit != null) {
            g.setStatus(Constants.GOODS_REJECTED);
            g.setAuditRemark(truncate("命中敏感词：" + hit, 200));
        } else {
            g.setStatus(Constants.GOODS_PENDING);
            g.setAuditRemark("");
        }
        g.setAuditedBy(null);
        g.setAuditedAt(null);
        g.setUpdatedAt(now);
        goodsRepository.save(g);
        if (hit != null) {
            notifyPublisher(g, "物品重新上架未通过初筛",
                    "你重新提交的《" + g.getTitle() + "》包含敏感词，已直接驳回：" + hit + "。请修改后重新提交。", Constants.BIZ_GOODS);
        }
        cacheService.evictAll();
        return toDetail(g, cu, null, true);
    }

    // ------------------------------------------------------------ 我的发布 / 可下架检查

    public PageResult<GoodsItemVO> mine(CurrentUser cu, String status, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        List<Criteria> ands = new ArrayList<>();
        ands.add(Criteria.where("userId").is(new ObjectId(cu.getId())));
        if (hasText(status)) {
            if (!GOODS_STATUSES.contains(status.trim())) {
                throw BizException.badRequest("物品状态不正确");
            }
            ands.add(Criteria.where("status").is(status.trim()));
        }
        Criteria criteria = new Criteria().andOperator(ands.toArray(new Criteria[0]));
        long total = mongo.count(Query.query(criteria), Goods.class);
        List<Goods> list = mongo.find(Query.query(criteria)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Goods.class);
        return PageResult.of(toItems(list), total, p, s);
    }

    public Map<String, Object> canOffline(String id, CurrentUser cu) {
        cu.requireRealNameUser();
        Goods g = requireGoods(id);
        requireOwner(g, cu);
        Map<String, Object> res = new LinkedHashMap<>();
        if (!Constants.GOODS_ON_SALE.equals(g.getStatus())) {
            res.put("canOffline", false);
            res.put("reason", "当前状态不可下架");
            return res;
        }
        if (social.hasActiveAppoint(g.getId().toHexString())) {
            res.put("canOffline", false);
            res.put("reason", "有进行中的预约，请先取消");
            return res;
        }
        res.put("canOffline", true);
        res.put("reason", null);
        return res;
    }

    // ------------------------------------------------------------ 同类物品推荐（公开）

    public List<GoodsItemVO> similar(String id, Integer limit, CurrentUser cu) {
        Goods g = requireGoods(id);
        boolean owner = cu != null && g.getUserId() != null && cu.getId().equals(g.getUserId().toHexString());
        if (!owner && !Constants.GOODS_ON_SALE.equals(g.getStatus())) {
            throw BizException.notFound("物品不存在");
        }
        int lim = (limit == null || limit <= 0) ? 4 : Math.min(limit, 20);
        Query q = Query.query(Criteria.where("status").is(Constants.GOODS_ON_SALE)
                        .and("category").is(g.getCategory())
                        .and("_id").ne(g.getId()))
                .with(Sort.by(Sort.Order.desc("collectCount"), Sort.Order.desc("viewCount"), Sort.Order.desc("createdAt")))
                .limit(lim);
        List<Goods> list = mongo.find(q, Goods.class);
        return toItems(list);
    }

    // ------------------------------------------------------------ 内部接口（Feign）

    public GoodsBrief internalGet(String id) {
        return toBrief(requireGoods(id));
    }

    public List<GoodsBrief> internalBatch(List<String> ids) {
        Set<ObjectId> oids = new LinkedHashSet<>();
        if (ids != null) {
            for (String s : ids) {
                if (s != null && ObjectId.isValid(s.trim())) {
                    oids.add(new ObjectId(s.trim()));
                }
            }
        }
        List<GoodsBrief> list = new ArrayList<>();
        if (oids.isEmpty()) {
            return list;
        }
        for (Goods g : goodsRepository.findAllById(oids)) {
            list.add(toBrief(g));
        }
        return list;
    }

    /** 预约联动：ON_SALE → RESERVED；RESERVED → ON_SALE / COMPLETED */
    public GoodsBrief internalChangeStatus(String id, String target) {
        Goods g = requireGoods(id);
        String cur = g.getStatus();
        boolean ok = (Constants.GOODS_ON_SALE.equals(cur) && Constants.GOODS_RESERVED.equals(target))
                || (Constants.GOODS_RESERVED.equals(cur)
                && (Constants.GOODS_ON_SALE.equals(target) || Constants.GOODS_COMPLETED.equals(target)));
        if (!ok) {
            throw BizException.conflict("物品当前状态不允许该操作");
        }
        g.setStatus(target);
        g.setUpdatedAt(DateTimeUtil.now());
        goodsRepository.save(g);
        cacheService.evictAll();
        return toBrief(g);
    }

    public void evictCaches() {
        cacheService.evictAll();
    }

    /** 推荐服务用：全部在售物品（按热度排序），由推荐服务自行排序与截取 */
    public List<GoodsItemVO> internalCandidates(Integer limit) {
        int lim = (limit == null || limit <= 0) ? 500 : Math.min(limit, 1000);
        List<Goods> list = mongo.find(Query.query(Criteria.where("status").is(Constants.GOODS_ON_SALE))
                .with(Sort.by(Sort.Order.desc("collectCount"), Sort.Order.desc("viewCount"), Sort.Order.desc("createdAt")))
                .limit(lim), Goods.class);
        return assembler.toItems(list);
    }

    // ------------------------------------------------------------ 管理端内部接口

    /**
     * 物品审核列表：不传 status 返回审核相关状态（PENDING / ON_SALE / REJECTED）的全部物品；
     * 传了 status 按状态过滤。按发布时间倒序，不分页。
     */
    public List<GoodsAuditItem> adminAuditList(String status) {
        Criteria c;
        if (hasText(status)) {
            if (!GOODS_STATUSES.contains(status.trim())) {
                throw BizException.badRequest("物品状态不正确");
            }
            c = Criteria.where("status").is(status.trim());
        } else {
            c = Criteria.where("status").in(Constants.GOODS_PENDING, Constants.GOODS_ON_SALE, Constants.GOODS_REJECTED);
        }
        List<Goods> list = mongo.find(Query.query(c).with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"))),
                Goods.class);
        Map<String, UserBrief> sellers = users.batch(list.stream().map(g -> hex(g.getUserId())).toList());
        List<GoodsAuditItem> out = new ArrayList<>();
        for (Goods g : list) {
            GoodsAuditItem item = new GoodsAuditItem();
            item.setId(hex(g.getId()));
            item.setTitle(g.getTitle());
            item.setCover((g.getImages() != null && !g.getImages().isEmpty()) ? g.getImages().get(0) : "");
            item.setCategory(g.getCategory());
            item.setTradeMode(g.getTradeMode());
            item.setSellerId(hex(g.getUserId()));
            UserBrief seller = sellers.get(hex(g.getUserId()));
            item.setSellerName(seller == null ? null : seller.getNickname());
            item.setStatus(g.getStatus());
            item.setAuditRemark(g.getAuditRemark());
            item.setCreatedAt(g.getCreatedAt());
            item.setDescription(g.getDescription());
            out.add(item);
        }
        return out;
    }

    /** 管理端审核：只有 PENDING 可审；通过变 ON_SALE（并触发求购撮合），驳回变 REJECTED 并写 auditRemark */
    public GoodsBrief adminAudit(String id, String targetStatus, String reason, String adminId) {
        Goods g = requireGoods(id);
        if (!Constants.GOODS_PENDING.equals(g.getStatus())) {
            throw BizException.conflict("只有待审核的物品可以审核");
        }
        if (!Constants.GOODS_ON_SALE.equals(targetStatus) && !Constants.GOODS_REJECTED.equals(targetStatus)) {
            throw BizException.badRequest("审核结果只能是 ON_SALE 或 REJECTED");
        }
        LocalDateTime now = DateTimeUtil.now();
        g.setStatus(targetStatus);
        g.setAuditedBy(parseOid(adminId));
        g.setAuditedAt(now);
        g.setUpdatedAt(now);
        if (Constants.GOODS_REJECTED.equals(targetStatus)) {
            String r = hasText(reason) ? reason.trim() : "审核未通过";
            g.setAuditRemark(truncate(r, 200));
        } else {
            g.setAuditRemark("");
        }
        goodsRepository.save(g);
        if (Constants.GOODS_ON_SALE.equals(targetStatus)) {
            notifyPublisher(g, "物品审核通过",
                    "你发布的《" + g.getTitle() + "》已通过审核，现已上架展示。", Constants.BIZ_GOODS);
            // 新上架物品触发求购撮合
            try {
                wantBuyService.matchForGoods(g);
            } catch (Exception e) {
                log.warn("物品上架触发求购撮合失败 goodsId={}: {}", id, e.getMessage());
            }
        } else {
            notifyPublisher(g, "物品审核未通过",
                    "你发布的《" + g.getTitle() + "》未通过审核，原因：" + g.getAuditRemark() + "。请修改后重新提交。",
                    Constants.BIZ_GOODS);
        }
        cacheService.evictAll();
        return toBrief(g);
    }

    /** 管理员强制下架违规物品：变 OFFLINE、写 auditRemark、推通知，并联动取消进行中的预约 */
    public GoodsBrief adminOffline(String id, String reason, String adminId) {
        Goods g = requireGoods(id);
        if (!hasText(reason)) {
            throw BizException.badRequest("请填写强制下架原因");
        }
        String r = truncate(reason.trim(), 200);
        g.setStatus(Constants.GOODS_OFFLINE);
        g.setAuditRemark(r);
        g.setUpdatedAt(DateTimeUtil.now());
        goodsRepository.save(g);
        notifyPublisher(g, "物品已被管理员下架",
                "你发布的《" + g.getTitle() + "》已被管理员强制下架，原因：" + r + "。", Constants.BIZ_GOODS);
        social.cancelByGoods(g.getId().toHexString(), r, adminId);
        cacheService.evictAll();
        return toBrief(g);
    }

    // ------------------------------------------------------------ 工具方法

    public Goods requireGoods(String id) {
        if (!ObjectId.isValid(id)) {
            throw BizException.notFound("物品不存在");
        }
        ObjectId oid = new ObjectId(id);
        Goods g = mongo.findById(oid, Goods.class, "goods");
        if (g == null) {
            throw BizException.notFound("物品不存在");
        }
        return g;
    }

    public void requireOwner(Goods g, CurrentUser cu) {
        if (g.getUserId() == null || !g.getUserId().toHexString().equals(cu.getId())) {
            throw BizException.forbidden("无权操作该物品");
        }
    }

    public List<GoodsItemVO> toItems(Collection<Goods> list) {
        return assembler.toItems(list);
    }

    private GoodsDetailVO toDetail(Goods g, CurrentUser cu, Boolean collected, boolean owner) {
        boolean col = collected != null ? collected
                : (cu != null && collectRepository.existsByUserIdAndGoodsId(new ObjectId(cu.getId()), g.getId()));
        UserBrief seller = users.one(hex(g.getUserId()));
        return GoodsDetailVO.from(g, seller, col, owner);
    }

    private void applyRequest(Goods g, GoodsRequest req, CurrentUser cu) {
        if (req == null) {
            throw BizException.badRequest("请求参数不能为空");
        }
        String title = trim(req.getTitle());
        if (title == null || title.length() < 2 || title.length() > 50) {
            throw BizException.badRequest("物品名称长度需为 2–50 字");
        }
        String category = trim(req.getCategory());
        if (category == null || !CATEGORIES.contains(category)) {
            throw BizException.badRequest("分类不正确");
        }
        String condition = trim(req.getCondition());
        if (condition == null || !CONDITIONS.contains(condition)) {
            throw BizException.badRequest("成色不正确");
        }
        String tradeMode = trim(req.getTradeMode());
        if (tradeMode == null || !TRADE_MODES.contains(tradeMode)) {
            throw BizException.badRequest("流转方式不正确");
        }
        String campus = hasText(req.getCampus()) ? req.getCampus().trim() : cu.getCampus();
        if (!Constants.isValidCampus(campus)) {
            throw BizException.badRequest("校区不正确");
        }
        String pickupPlace = trim(req.getPickupPlace());
        if (pickupPlace == null || pickupPlace.length() > 50) {
            throw BizException.badRequest("请填写自提地点（不超过 50 字）");
        }
        List<String> images = cleanList(req.getImages(), 5, 200, "图片最多上传 5 张", "图片路径不能为空且不超过 200 字");
        List<String> tags = cleanList(req.getTags(), 10, 20, "标签最多 10 个", "每个标签长度为 1–20 字");
        String description = trim(req.getDescription());
        if (description == null || description.length() > 1000) {
            throw BizException.badRequest("请填写物品描述（不超过 1000 字）");
        }
        String building = trim(req.getBuilding());
        if (building != null && building.length() > 50) {
            throw BizException.badRequest("楼栋不能超过 50 字");
        }
        // 发布者未公开楼栋时写 null，不参与楼栋筛选
        if (building != null && Boolean.FALSE.equals(cu.getShowBuilding())) {
            building = null;
        }
        String exchangeFor = trim(req.getExchangeFor());
        if (exchangeFor != null && exchangeFor.length() > 100) {
            throw BizException.badRequest("置换意向不能超过 100 字");
        }
        Double price = req.getPrice();
        Double deposit = req.getDeposit();
        Double rent = req.getRent();
        String rentUnit = trim(req.getRentUnit());
        if (price != null && price < 0) {
            throw BizException.badRequest("价格不能为负数");
        }
        if (deposit != null && deposit < 0) {
            throw BizException.badRequest("押金不能为负数");
        }
        if (rent != null && rent <= 0) {
            throw BizException.badRequest("租金必须大于 0");
        }
        switch (tradeMode) {
            case "SELL" -> {
                if (price == null || price <= 0) {
                    throw BizException.badRequest("出售价格必须大于 0");
                }
                rent = null;
                rentUnit = null;
                deposit = 0d;
                exchangeFor = null;
            }
            case "RENT" -> {
                if (rent == null) {
                    throw BizException.badRequest("出租必须填写租金");
                }
                if (rentUnit == null || !RENT_UNITS.contains(rentUnit)) {
                    throw BizException.badRequest("请选择正确的租金周期（DAY / WEEK / MONTH）");
                }
                price = 0d;
                deposit = deposit == null ? 0d : deposit;
                exchangeFor = null;
            }
            case "EXCHANGE" -> {
                price = 0d;
                deposit = 0d;
                rent = null;
                rentUnit = null;
            }
            default -> { // DONATE
                price = 0d;
                deposit = 0d;
                rent = null;
                rentUnit = null;
                exchangeFor = null;
            }
        }
        g.setTitle(title);
        g.setCategory(category);
        g.setCondition(condition);
        g.setTradeMode(tradeMode);
        g.setPrice(price);
        g.setDeposit(deposit);
        g.setRent(rent);
        g.setRentUnit(rentUnit);
        g.setExchangeFor(hasText(exchangeFor) ? exchangeFor : null);
        g.setCampus(campus);
        g.setBuilding(hasText(building) ? building : null);
        g.setPickupPlace(pickupPlace);
        g.setImages(images);
        g.setTags(tags);
        g.setDescription(description);
    }

    private String screenGoods(Goods g) {
        String text = g.getTitle() + " " + g.getDescription() + " " + String.join(" ", g.getTags() == null ? List.of() : g.getTags());
        return sensitiveWordService.screen(text);
    }

    private void notifyPublisher(Goods g, String title, String content, String bizType) {
        if (g.getUserId() == null) {
            return;
        }
        UserBrief seller = users.one(g.getUserId().toHexString());
        NoticeCreateRequest req = new NoticeCreateRequest();
        req.setUserId(g.getUserId().toHexString());
        req.setType(Constants.NOTICE_SYSTEM);
        req.setTitle(truncate(title, 50));
        req.setContent(truncate(content, 500));
        req.setBizType(bizType);
        req.setBizId(g.getId().toHexString());
        req.setSchool(seller != null && hasText(seller.getSchool()) ? seller.getSchool() : g.getSchool());
        req.setCampus(seller != null && Constants.isValidCampus(seller.getCampus()) ? seller.getCampus() : g.getCampus());
        social.notice(req);
    }

    public GoodsBrief toBrief(Goods g) {
        GoodsBrief b = new GoodsBrief();
        b.setId(hex(g.getId()));
        b.setUserId(hex(g.getUserId()));
        b.setTitle(g.getTitle());
        b.setCover((g.getImages() != null && !g.getImages().isEmpty()) ? g.getImages().get(0) : "");
        b.setCategory(g.getCategory());
        b.setCondition(g.getCondition());
        b.setTradeMode(g.getTradeMode());
        b.setPrice(g.getPrice());
        b.setDeposit(g.getDeposit());
        b.setRent(g.getRent());
        b.setRentUnit(g.getRentUnit());
        b.setExchangeFor(g.getExchangeFor());
        b.setCampus(g.getCampus());
        b.setSchool(g.getSchool());
        b.setBuilding(g.getBuilding());
        b.setPickupPlace(g.getPickupPlace());
        b.setImages(g.getImages() == null ? new ArrayList<>() : g.getImages());
        b.setTags(g.getTags() == null ? new ArrayList<>() : g.getTags());
        b.setDescription(g.getDescription());
        b.setStatus(g.getStatus());
        b.setAuditRemark(g.getAuditRemark());
        b.setViewCount(g.getViewCount());
        b.setCollectCount(g.getCollectCount());
        b.setCreatedAt(g.getCreatedAt());
        b.setUpdatedAt(g.getUpdatedAt());
        return b;
    }

    private PageResult<GoodsItemVO> readCache(String key) {
        try {
            String json = redis.opsForValue().get(key);
            if (json != null) {
                return objectMapper.readValue(json, new TypeReference<PageResult<GoodsItemVO>>() {
                });
            }
        } catch (Exception e) {
            log.warn("读取物品缓存失败: {}", e.getMessage());
        }
        return null;
    }

    private void writeCache(String key, PageResult<GoodsItemVO> value) {
        try {
            long ttl = 300 + ThreadLocalRandom.current().nextInt(60);
            redis.opsForValue().set(key, objectMapper.writeValueAsString(value), Duration.ofSeconds(ttl));
        } catch (Exception e) {
            log.warn("写入物品缓存失败: {}", e.getMessage());
        }
    }

    private static List<String> cleanList(List<String> src, int maxItems, int maxLen, String tooManyMsg, String itemMsg) {
        List<String> out = new ArrayList<>();
        if (src == null) {
            return out;
        }
        if (src.size() > maxItems) {
            throw BizException.badRequest(tooManyMsg);
        }
        for (String s : src) {
            String v = s == null ? "" : s.trim();
            if (v.isEmpty() || v.length() > maxLen) {
                throw BizException.badRequest(itemMsg);
            }
            out.add(v);
        }
        return out;
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }

    private static String trimOrNull(String s) {
        return hasText(s) ? s.trim() : null;
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }

    public static String hex(ObjectId id) {
        return id == null ? null : id.toHexString();
    }

    private static ObjectId parseOid(String s) {
        return (s != null && ObjectId.isValid(s)) ? new ObjectId(s) : null;
    }

    public static Double parsePrice(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException e) {
            throw BizException.badRequest(fieldName + "格式不正确");
        }
    }
}
