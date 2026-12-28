package com.shixu.goods.service;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.BehaviorEvent;
import com.shixu.common.dto.NoticeCreateRequest;
import com.shixu.common.dto.UserBrief;
import com.shixu.goods.dto.GoodsItemVO;
import com.shixu.goods.dto.WantBuyCreateResponse;
import com.shixu.goods.dto.WantBuyRequest;
import com.shixu.goods.dto.WantBuyVO;
import com.shixu.goods.entity.Goods;
import com.shixu.goods.entity.WantBuy;
import com.shixu.goods.feign.BehaviorGateway;
import com.shixu.goods.feign.SocialGateway;
import com.shixu.goods.feign.UserDirectory;
import com.shixu.goods.repository.WantBuyRepository;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 求购与撮合：
 *  - 只和 ON_SALE 且 tradeMode = SELL 的物品匹配；只有 OPEN 状态的求购参与匹配
 *  - 关键词命中物品标题或标签，再叠加分类、校区、价格条件
 *  - 命中后 status = MATCHED，写 matchedGoodsId / matchedAt，给求购方与卖家双向推送 notice
 */
@Service
public class WantBuyService {

    public static final Set<String> WANT_STATUSES = Set.of("OPEN", "MATCHED", "CLOSED");
    private static final int NOTIFY_SELLER_LIMIT = 5;

    private final MongoTemplate mongo;
    private final WantBuyRepository wantBuyRepository;
    private final UserDirectory users;
    private final SocialGateway social;
    private final BehaviorGateway behaviors;
    private final GoodsAssembler assembler;

    public WantBuyService(MongoTemplate mongo, WantBuyRepository wantBuyRepository, UserDirectory users,
                          SocialGateway social, BehaviorGateway behaviors, GoodsAssembler assembler) {
        this.mongo = mongo;
        this.wantBuyRepository = wantBuyRepository;
        this.users = users;
        this.social = social;
        this.behaviors = behaviors;
        this.assembler = assembler;
    }

    // ------------------------------------------------------------ 列表（公开）

    public PageResult<WantBuyVO> list(String keyword, String status, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        List<Criteria> ands = new ArrayList<>();
        if (hasText(status)) {
            if (!WANT_STATUSES.contains(status.trim())) {
                throw BizException.badRequest("求购状态不正确");
            }
            ands.add(Criteria.where("status").is(status.trim()));
        }
        if (hasText(keyword)) {
            String rx = Pattern.quote(keyword.trim());
            ands.add(new Criteria().orOperator(
                    Criteria.where("description").regex(rx, "i"),
                    Criteria.where("keywords").regex(rx, "i")));
        }
        Criteria criteria = ands.isEmpty() ? new Criteria()
                : new Criteria().andOperator(ands.toArray(new Criteria[0]));
        long total = mongo.count(Query.query(criteria), WantBuy.class);
        List<WantBuy> list = mongo.find(Query.query(criteria)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), WantBuy.class);
        return PageResult.of(toVOs(list), total, p, s);
    }

    // ------------------------------------------------------------ 发布 / 编辑 / 关闭

    public WantBuyCreateResponse create(WantBuyRequest req, CurrentUser cu) {
        cu.requireRealNameUser();
        WantBuy w = new WantBuy();
        applyRequest(w, req);
        LocalDateTime now = DateTimeUtil.now();
        w.setUserId(new ObjectId(cu.getId()));
        w.setSchool(Constants.SCHOOL);
        w.setStatus("OPEN");
        w.setCreatedAt(now);
        w.setUpdatedAt(now);
        wantBuyRepository.save(w);

        // 发布求购记 WANT_BUY 行为（goodsId 缺省、refId 为求购 id、category 为求购期望分类）
        BehaviorEvent ev = new BehaviorEvent();
        ev.setUserId(cu.getId());
        ev.setType(Constants.BEHAVIOR_WANT_BUY);
        ev.setCategory(w.getCategory());
        ev.setRefId(w.getId().toHexString());
        ev.setSchool(cu.getSchool() == null ? Constants.SCHOOL : cu.getSchool());
        ev.setCampus(cu.getCampus());
        behaviors.record(ev);

        List<Goods> matches = matchAndApply(w, cu);
        return new WantBuyCreateResponse(w.getId().toHexString(), (long) matches.size(), w.getStatus());
    }

    public WantBuyVO update(String id, WantBuyRequest req, CurrentUser cu) {
        cu.requireRealNameUser();
        WantBuy w = requireWant(id);
        requireOwner(w, cu);
        if ("CLOSED".equals(w.getStatus())) {
            throw BizException.conflict("求购已关闭，不能修改");
        }
        applyRequest(w, req);
        // 修改后重新匹配：先回到 OPEN，再按最新条件匹配
        w.setStatus("OPEN");
        w.setMatchedGoodsId(null);
        w.setMatchedAt(null);
        w.setUpdatedAt(DateTimeUtil.now());
        wantBuyRepository.save(w);
        matchAndApply(w, cu);
        return toVO(w, matchesSafe(w).size());
    }

    public WantBuyVO close(String id, CurrentUser cu) {
        cu.requireRealNameUser();
        WantBuy w = requireWant(id);
        requireOwner(w, cu);
        if ("CLOSED".equals(w.getStatus())) {
            throw BizException.conflict("求购已关闭");
        }
        LocalDateTime now = DateTimeUtil.now();
        w.setStatus("CLOSED");
        w.setClosedAt(now);
        w.setUpdatedAt(now);
        wantBuyRepository.save(w);
        return toVO(w, 0L);
    }

    public PageResult<WantBuyVO> mine(CurrentUser cu, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        Criteria criteria = Criteria.where("userId").is(new ObjectId(cu.getId()));
        long total = mongo.count(Query.query(criteria), WantBuy.class);
        List<WantBuy> list = mongo.find(Query.query(criteria)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), WantBuy.class);
        return PageResult.of(toVOs(list), total, p, s);
    }

    // ------------------------------------------------------------ 匹配结果（公开）

    public List<GoodsItemVO> matches(String id) {
        WantBuy w = requireWant(id);
        List<Goods> matched = findMatches(w);
        return assembler.toItems(matched);
    }

    // ------------------------------------------------------------ 撮合

    /** 物品审核通过变为 ON_SALE 时调用：把能匹配上的 OPEN 求购置为 MATCHED 并双向通知 */
    public void matchForGoods(Goods goods) {
        if (!Constants.GOODS_ON_SALE.equals(goods.getStatus()) || !"SELL".equals(goods.getTradeMode())) {
            return;
        }
        List<WantBuy> openWants = wantBuyRepository.findByStatus("OPEN");
        for (WantBuy w : openWants) {
            if (w.getMatchedGoodsId() != null || !matches(w, goods)) {
                continue;
            }
            LocalDateTime now = DateTimeUtil.now();
            w.setStatus("MATCHED");
            w.setMatchedGoodsId(goods.getId());
            w.setMatchedAt(now);
            w.setUpdatedAt(now);
            wantBuyRepository.save(w);
            notifyWantOwnerMatched(w, goods, false);
            notifySellerMatched(goods, w);
        }
    }

    /** 按求购条件查匹配的在售物品（按发布时间倒序） */
    private List<Goods> findMatches(WantBuy w) {
        List<Criteria> ands = new ArrayList<>();
        ands.add(Criteria.where("status").is(Constants.GOODS_ON_SALE));
        ands.add(Criteria.where("tradeMode").is("SELL"));
        if (hasText(w.getCategory())) {
            ands.add(Criteria.where("category").is(w.getCategory()));
        }
        if (hasText(w.getCampus())) {
            ands.add(Criteria.where("campus").is(w.getCampus()));
        }
        if (w.getExpectPrice() != null) {
            ands.add(Criteria.where("price").lte(w.getExpectPrice()));
        }
        Criteria criteria = new Criteria().andOperator(ands.toArray(new Criteria[0]));
        List<Goods> candidates = mongo.find(Query.query(criteria)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .limit(200), Goods.class);
        List<Goods> matched = new ArrayList<>();
        for (Goods g : candidates) {
            if (matches(w, g)) {
                matched.add(g);
            }
        }
        return matched;
    }

    /** 单个求购与单个物品是否匹配（分类、校区、价格、关键词命中标题或标签） */
    private boolean matches(WantBuy w, Goods g) {
        if (!Constants.GOODS_ON_SALE.equals(g.getStatus()) || !"SELL".equals(g.getTradeMode())) {
            return false;
        }
        if (hasText(w.getCategory()) && !w.getCategory().equals(g.getCategory())) {
            return false;
        }
        if (hasText(w.getCampus()) && !w.getCampus().equals(g.getCampus())) {
            return false;
        }
        if (w.getExpectPrice() != null && g.getPrice() != null && g.getPrice() > w.getExpectPrice()) {
            return false;
        }
        List<String> keywords = w.getKeywords();
        if (keywords == null || keywords.isEmpty()) {
            return false;
        }
        String title = norm(g.getTitle());
        List<String> tags = new ArrayList<>();
        if (g.getTags() != null) {
            for (String t : g.getTags()) {
                tags.add(norm(t));
            }
        }
        for (String k : keywords) {
            if (keywordHit(k, title, tags)) {
                return true;
            }
        }
        return false;
    }

    /** 关键词命中：包含匹配；较长关键词（≥3 字）再允许连续两字命中，与前端原型匹配规则一致 */
    private boolean keywordHit(String keyword, String title, List<String> tags) {
        String k = norm(keyword);
        if (k.isEmpty()) {
            return false;
        }
        if (title.contains(k) || tags.stream().anyMatch(t -> t.contains(k))) {
            return true;
        }
        if (k.length() >= 3) {
            for (int i = 0; i + 2 <= k.length(); i++) {
                String bi = k.substring(i, i + 2);
                if (title.contains(bi) || tags.stream().anyMatch(t -> t.contains(bi))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 对求购执行匹配并回写状态 / 命中物品，命中时给求购方与卖家推通知 */
    private List<Goods> matchAndApply(WantBuy w, CurrentUser cu) {
        List<Goods> matched = findMatches(w);
        if (matched.isEmpty()) {
            w.setStatus("OPEN");
            w.setMatchedGoodsId(null);
            w.setMatchedAt(null);
        } else {
            w.setStatus("MATCHED");
            w.setMatchedGoodsId(matched.get(0).getId());
            w.setMatchedAt(DateTimeUtil.now());
        }
        wantBuyRepository.save(w);
        if (!matched.isEmpty()) {
            notifyWantOwnerMatched(w, matched.get(0), true, cu, matched.size());
            int n = 0;
            for (Goods g : matched) {
                String sellerId = GoodsService.hex(g.getUserId());
                if (w.getUserId() != null && w.getUserId().toHexString().equals(sellerId)) {
                    continue; // 自己的物品不给自己推卖家通知
                }
                notifySellerMatched(g, w);
                if (++n >= NOTIFY_SELLER_LIMIT) {
                    break;
                }
            }
        }
        return matched;
    }

    private void notifyWantOwnerMatched(WantBuy w, Goods first, boolean multi) {
        notifyWantOwnerMatched(w, first, multi, null, 1);
    }

    private void notifyWantOwnerMatched(WantBuy w, Goods first, boolean multi, CurrentUser cu, int count) {
        String wantTitle = wantTitle(w);
        NoticeCreateRequest req = new NoticeCreateRequest();
        req.setUserId(w.getUserId().toHexString());
        req.setType(Constants.NOTICE_MATCH);
        req.setBizType(Constants.BIZ_WANT_BUY);
        req.setBizId(w.getId().toHexString());
        req.setTitle(truncate("求购匹配到在售物品", 50));
        String content = multi
                ? "你的求购「" + wantTitle + "」匹配到 " + count + " 件在售闲置，如《" + first.getTitle() + "》，快去看看。"
                : "你的求购「" + wantTitle + "」匹配到《" + first.getTitle() + "》，快去看看。";
        req.setContent(truncate(content, 500));
        req.setSchool(hasText(w.getSchool()) ? w.getSchool() : Constants.SCHOOL);
        String campus = null;
        if (cu != null && Constants.isValidCampus(cu.getCampus())) {
            campus = cu.getCampus();
        } else {
            UserBrief owner = users.one(w.getUserId().toHexString());
            if (owner != null && Constants.isValidCampus(owner.getCampus())) {
                campus = owner.getCampus();
            }
        }
        req.setCampus(Constants.isValidCampus(campus) ? campus : "HANGKONG");
        social.notice(req);
    }

    private void notifySellerMatched(Goods g, WantBuy w) {
        if (g.getUserId() == null) {
            return;
        }
        NoticeCreateRequest req = new NoticeCreateRequest();
        req.setUserId(g.getUserId().toHexString());
        req.setType(Constants.NOTICE_MATCH);
        req.setBizType(Constants.BIZ_GOODS);
        req.setBizId(g.getId().toHexString());
        req.setTitle(truncate("有同学正在求购你的物品", 50));
        req.setContent(truncate("有同学发布了求购「" + wantTitle(w) + "」，与你发布的在售物品《" + g.getTitle()
                + "》匹配，可前往沟通。", 500));
        req.setSchool(hasText(g.getSchool()) ? g.getSchool() : Constants.SCHOOL);
        String campus = g.getCampus();
        UserBrief seller = users.one(g.getUserId().toHexString());
        if (seller != null && Constants.isValidCampus(seller.getCampus())) {
            campus = seller.getCampus();
        }
        req.setCampus(Constants.isValidCampus(campus) ? campus : "HANGKONG");
        social.notice(req);
    }

    // ------------------------------------------------------------ 请求校验与转换

    private void applyRequest(WantBuy w, WantBuyRequest req) {
        if (req == null) {
            throw BizException.badRequest("请求参数不能为空");
        }
        String description = req.getDescription() == null ? null : req.getDescription().trim();
        if (description == null || description.length() < 2 || description.length() > 200) {
            throw BizException.badRequest("求购描述长度需为 2–200 字");
        }
        List<String> keywords = new ArrayList<>();
        if (req.getKeywords() != null && !req.getKeywords().isEmpty()) {
            for (String k : req.getKeywords()) {
                String v = k == null ? "" : k.trim();
                if (v.isEmpty() || v.length() > 20) {
                    throw BizException.badRequest("每个关键词长度为 1–20 字");
                }
                keywords.add(v);
            }
        } else if (hasText(req.getTitle())) {
            // 兼容前端旧字段：title 作为唯一关键词（也兼容空格/逗号分隔的多个词）
            for (String part : req.getTitle().trim().split("[\\s,，、]+")) {
                String v = part.trim();
                if (v.isEmpty()) {
                    continue;
                }
                if (v.length() > 20) {
                    throw BizException.badRequest("每个关键词长度为 1–20 字");
                }
                keywords.add(v);
            }
        }
        if (keywords.isEmpty() || keywords.size() > 10) {
            throw BizException.badRequest("请填写 1–10 个求购关键词");
        }
        // 去重保持顺序
        List<String> dedup = new ArrayList<>(new java.util.LinkedHashSet<>(keywords));
        String category = req.getCategory() == null ? null : req.getCategory().trim();
        if (category != null && category.isEmpty()) {
            category = null;
        }
        if (category != null && !GoodsService.CATEGORIES.contains(category)) {
            throw BizException.badRequest("期望分类不正确");
        }
        String campus = req.getCampus() == null ? null : req.getCampus().trim();
        if (campus != null && campus.isEmpty()) {
            campus = null;
        }
        if (campus != null && !Constants.isValidCampus(campus)) {
            throw BizException.badRequest("期望校区不正确");
        }
        Double expectPrice = req.getExpectPrice();
        if (expectPrice != null && expectPrice < 0) {
            throw BizException.badRequest("期望价格不能为负数");
        }
        // 前端未填期望价时会传 0（与原型一致按“不限”处理），统一归一为 null；出售物品价格必大于 0，0 本身也匹配不到任何物品
        if (expectPrice != null && expectPrice == 0d) {
            expectPrice = null;
        }
        w.setDescription(description);
        w.setKeywords(dedup);
        w.setCategory(category);
        w.setCampus(campus);
        w.setExpectPrice(expectPrice);
    }

    private WantBuy requireWant(String id) {
        if (!ObjectId.isValid(id)) {
            throw BizException.notFound("求购不存在");
        }
        WantBuy w = mongo.findById(new ObjectId(id), WantBuy.class, "want_buy");
        if (w == null) {
            throw BizException.notFound("求购不存在");
        }
        return w;
    }

    private void requireOwner(WantBuy w, CurrentUser cu) {
        if (w.getUserId() == null || !w.getUserId().toHexString().equals(cu.getId())) {
            throw BizException.forbidden("无权操作该求购");
        }
    }

    private List<WantBuyVO> toVOs(List<WantBuy> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Set<String> ownerIds = new HashSet<>();
        for (WantBuy w : list) {
            if (w.getUserId() != null) {
                ownerIds.add(w.getUserId().toHexString());
            }
        }
        Map<String, UserBrief> owners = users.batch(ownerIds);
        List<WantBuyVO> out = new ArrayList<>();
        for (WantBuy w : list) {
            long count = "CLOSED".equals(w.getStatus()) ? 0L : matchesSafe(w).size();
            out.add(toVO(w, count, owners.get(GoodsService.hex(w.getUserId()))));
        }
        return out;
    }

    private WantBuyVO toVO(WantBuy w, long matchCount) {
        return toVO(w, matchCount, users.one(GoodsService.hex(w.getUserId())));
    }

    private WantBuyVO toVO(WantBuy w, long matchCount, UserBrief owner) {
        WantBuyVO v = new WantBuyVO();
        v.setId(GoodsService.hex(w.getId()));
        v.setUserId(GoodsService.hex(w.getUserId()));
        v.setOwnerName(owner == null ? null : owner.getNickname());
        List<String> keywords = w.getKeywords() == null ? new ArrayList<>() : w.getKeywords();
        v.setKeywords(keywords);
        v.setTitle(keywords.isEmpty() ? "" : keywords.get(0));
        v.setDescription(w.getDescription());
        v.setCategory(w.getCategory());
        v.setCampus(w.getCampus());
        v.setExpectPrice(GoodsItemVO.num(w.getExpectPrice()));
        v.setStatus(w.getStatus());
        v.setMatchedGoodsId(GoodsService.hex(w.getMatchedGoodsId()));
        v.setMatchedAt(w.getMatchedAt());
        v.setMatchCount(matchCount);
        v.setCreatedAt(w.getCreatedAt());
        v.setUpdatedAt(w.getUpdatedAt());
        v.setClosedAt(w.getClosedAt());
        return v;
    }

    private List<Goods> matchesSafe(WantBuy w) {
        try {
            return findMatches(w);
        } catch (Exception e) {
            return List.of();
        }
    }

    private static String wantTitle(WantBuy w) {
        return (w.getKeywords() != null && !w.getKeywords().isEmpty()) ? w.getKeywords().get(0) : "";
    }

    private static String norm(String s) {
        if (s == null) {
            return "";
        }
        return s.toLowerCase().replaceAll("[\\s（）()《》【】\\[\\]，,。.、_\\-+]", "");
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}
