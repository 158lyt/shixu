package com.shixu.recommend.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shixu.common.Result;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.recommend.entity.Behavior;
import com.shixu.recommend.feign.GoodsClient;
import lombok.extern.slf4j.Slf4j;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 智能推荐：
 *  - 行为权重 VIEW 1 / WANT_BUY 2 / COLLECT 3 / APPOINT 4 / COMPLETE 5，同一用户对同一物品的行为按权重求和（单格上限 10）
 *  - 基于物品的协同过滤（余弦相似度）：优先推荐相似物品；不可用时降级为分类偏好（CATEGORY），再降级为校区/全站热门（HOT）
 *  - 首页推荐、热门列表优先读 Redis；物品状态变更、行为写入、管理员刷新缓存时删除缓存
 *  - /recommend/home、/recommend/hot 返回 { strategy, items }
 */
@Slf4j
@Service
public class RecommendService {

    private static final Map<String, Integer> WEIGHTS = Map.of(
            "VIEW", 1, "WANT_BUY", 2, "COLLECT", 3, "APPOINT", 4, "COMPLETE", 5);
    private static final String CACHE_PREFIX = "shixu:cache:recommend:";
    private static final double CELL_CAP = 10.0;

    private final MongoTemplate mongo;
    private final GoodsClient goodsClient;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public RecommendService(MongoTemplate mongo, GoodsClient goodsClient, StringRedisTemplate redis,
                            ObjectMapper objectMapper) {
        this.mongo = mongo;
        this.goodsClient = goodsClient;
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 对外接口

    /** 首页推荐：{ strategy: CF / CATEGORY / HOT, items } */
    public Map<String, Object> home(CurrentUser cu, Integer limit) {
        int lim = normalizeLimit(limit, 8);
        String uid = cu == null ? "anon" : cu.getId();
        String key = CACHE_PREFIX + "home:" + uid + ":" + lim;
        Map<String, Object> cached = readCache(key);
        if (cached != null) {
            return cached;
        }
        Map<String, Object> res = computeHome(cu, lim);
        // 降级为空结果时不写缓存，下游恢复后能立即拿到正常推荐
        if (res.get("items") instanceof List<?> items && !items.isEmpty()) {
            writeCache(key, res);
        }
        return res;
    }

    /** 热门物品：{ strategy: HOT, items } */
    public Map<String, Object> hot(Integer limit) {
        int lim = normalizeLimit(limit, 8);
        String key = CACHE_PREFIX + "hot:" + lim;
        Map<String, Object> cached = readCache(key);
        if (cached != null) {
            return cached;
        }
        List<Map<String, Object>> candidates = fetchCandidates();
        List<Map<String, Object>> items = new ArrayList<>(candidates.subList(0, Math.min(lim, candidates.size())));
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("strategy", "HOT");
        res.put("items", items);
        if (!items.isEmpty()) {
            writeCache(key, res);
        }
        return res;
    }

    public void evictCache() {
        try {
            Set<String> keys = redis.keys(CACHE_PREFIX + "*");
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        } catch (Exception e) {
            log.warn("清理推荐缓存失败: {}", e.getMessage());
        }
    }

    // ------------------------------------------------------------ 推荐计算

    private Map<String, Object> computeHome(CurrentUser cu, int lim) {
        List<Map<String, Object>> candidates = fetchCandidates();
        Map<String, Object> res = new LinkedHashMap<>();
        List<Map<String, Object>> items = new ArrayList<>();
        Set<String> picked = new LinkedHashSet<>();
        String strategy = "HOT";
        Set<String> interacted = new HashSet<>();
        List<Behavior> mine = List.of();

        if (cu != null && !candidates.isEmpty()) {
            mine = mongo.find(Query.query(Criteria.where("userId").is(new ObjectId(cu.getId()))),
                    Behavior.class, "behavior");
            Map<String, Double> myVec = new LinkedHashMap<>();
            for (Behavior b : mine) {
                if (b.getGoodsId() != null) {
                    String gid = b.getGoodsId().toHexString();
                    interacted.add(gid);
                    myVec.merge(gid, (double) weight(b.getType()), Double::sum);
                }
            }
            myVec.replaceAll((k, v) -> Math.min(v, CELL_CAP));
            if (!myVec.isEmpty()) {
                // 全量用户—物品评分矩阵（单格上限 10）
                Map<String, Map<String, Double>> itemUsers = new HashMap<>();
                List<Behavior> all = mongo.find(Query.query(Criteria.where("goodsId").ne(null)),
                        Behavior.class, "behavior");
                for (Behavior b : all) {
                    if (b.getGoodsId() == null || b.getUserId() == null) {
                        continue;
                    }
                    itemUsers.computeIfAbsent(b.getGoodsId().toHexString(), k -> new HashMap<>())
                            .merge(b.getUserId().toHexString(), (double) weight(b.getType()), Double::sum);
                }
                itemUsers.values().forEach(um -> um.replaceAll((k, v) -> Math.min(v, CELL_CAP)));

                Map<String, Double> cfScores = new HashMap<>();
                for (Map<String, Object> c : candidates) {
                    String cid = idOf(c);
                    if (interacted.contains(cid)) {
                        continue;
                    }
                    Map<String, Double> cUsers = itemUsers.get(cid);
                    if (cUsers == null) {
                        continue;
                    }
                    double score = 0;
                    for (Map.Entry<String, Double> e : myVec.entrySet()) {
                        Map<String, Double> iUsers = itemUsers.get(e.getKey());
                        if (iUsers == null) {
                            continue;
                        }
                        double sim = cosine(iUsers, cUsers);
                        if (sim > 0) {
                            score += sim * e.getValue();
                        }
                    }
                    if (score > 0) {
                        cfScores.put(cid, score);
                    }
                }
                if (!cfScores.isEmpty()) {
                    strategy = "CF";
                    List<Map<String, Object>> cfItems = new ArrayList<>();
                    for (Map<String, Object> c : candidates) {
                        if (cfScores.containsKey(idOf(c))) {
                            cfItems.add(c);
                        }
                    }
                    cfItems.sort((a, b) -> Double.compare(cfScores.get(idOf(b)), cfScores.get(idOf(a))));
                    for (Map<String, Object> c : cfItems) {
                        if (items.size() >= lim) {
                            break;
                        }
                        if (picked.add(idOf(c))) {
                            items.add(c);
                        }
                    }
                }
            }
        }

        // 分类偏好兜底（CATEGORY）：来自求购期望分类与历史互动物品的分类
        if (items.size() < lim) {
            Map<String, Double> catPref = new HashMap<>();
            for (Behavior b : mine) {
                if ("WANT_BUY".equals(b.getType()) && b.getCategory() != null) {
                    catPref.merge(b.getCategory(), 2.0, Double::sum);
                }
            }
            if (!interacted.isEmpty()) {
                try {
                    Result<List<GoodsBrief>> r = goodsClient.batch(new ArrayList<>(interacted));
                    if (r != null && r.getCode() == 0 && r.getData() != null) {
                        for (GoodsBrief gb : r.getData()) {
                            if (gb.getCategory() != null) {
                                catPref.merge(gb.getCategory(), 1.0, Double::sum);
                            }
                        }
                    }
                } catch (Exception e) {
                    log.warn("获取历史互动物品分类失败: {}", e.getMessage());
                }
            }
            if (!catPref.isEmpty()) {
                List<Map<String, Object>> catItems = new ArrayList<>();
                for (Map<String, Object> c : candidates) {
                    String cid = idOf(c);
                    if (interacted.contains(cid)) {
                        continue;
                    }
                    Object cat = c.get("category");
                    if (cat != null && catPref.containsKey(String.valueOf(cat))) {
                        catItems.add(c);
                    }
                }
                // 稳定排序：同偏好分值内保持候选原有热度顺序
                catItems.sort((a, b) -> Double.compare(
                        catPref.get(String.valueOf(b.get("category"))), catPref.get(String.valueOf(a.get("category")))));
                for (Map<String, Object> c : catItems) {
                    if (items.size() >= lim) {
                        break;
                    }
                    if (picked.add(idOf(c))) {
                        items.add(c);
                    }
                }
                if ("HOT".equals(strategy) && !items.isEmpty()) {
                    strategy = "CATEGORY";
                }
            }
        }

        // 热门兜底补齐（跳过已交互过的物品）
        if (items.size() < lim) {
            for (Map<String, Object> c : candidates) {
                if (items.size() >= lim) {
                    break;
                }
                String cid = idOf(c);
                if (interacted.contains(cid)) {
                    continue;
                }
                if (picked.add(cid)) {
                    items.add(c);
                }
            }
        }

        res.put("strategy", strategy);
        res.put("items", items);
        return res;
    }

    private List<Map<String, Object>> fetchCandidates() {
        try {
            Result<List<Map<String, Object>>> r = goodsClient.candidates(500);
            if (r != null && r.getCode() == 0 && r.getData() != null) {
                return r.getData();
            }
        } catch (Exception e) {
            log.warn("获取候选物品失败（推荐降级为空列表）: {}", e.getMessage());
        }
        return new ArrayList<>();
    }

    /** 余弦相似度：两个物品在“用户—评分”向量空间中的相似程度 */
    private static double cosine(Map<String, Double> a, Map<String, Double> b) {
        Map<String, Double> small = a.size() <= b.size() ? a : b;
        Map<String, Double> large = a.size() <= b.size() ? b : a;
        double dot = 0;
        for (Map.Entry<String, Double> e : small.entrySet()) {
            Double v = large.get(e.getKey());
            if (v != null) {
                dot += e.getValue() * v;
            }
        }
        if (dot <= 0) {
            return 0;
        }
        double na = 0;
        for (Double v : a.values()) {
            na += v * v;
        }
        double nb = 0;
        for (Double v : b.values()) {
            nb += v * v;
        }
        double denom = Math.sqrt(na) * Math.sqrt(nb);
        return denom == 0 ? 0 : dot / denom;
    }

    private static int weight(String type) {
        return WEIGHTS.getOrDefault(type, 1);
    }

    private static String idOf(Map<String, Object> item) {
        Object id = item.get("id");
        return id == null ? "" : String.valueOf(id);
    }

    private static int normalizeLimit(Integer limit, int def) {
        if (limit == null || limit <= 0) {
            return def;
        }
        return Math.min(limit, 50);
    }

    // ------------------------------------------------------------ 缓存

    private Map<String, Object> readCache(String key) {
        try {
            String json = redis.opsForValue().get(key);
            if (json != null) {
                return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {
                });
            }
        } catch (Exception e) {
            log.warn("读取推荐缓存失败: {}", e.getMessage());
        }
        return null;
    }

    private void writeCache(String key, Map<String, Object> value) {
        try {
            long ttl = 300 + ThreadLocalRandom.current().nextInt(60);
            redis.opsForValue().set(key, objectMapper.writeValueAsString(value), Duration.ofSeconds(ttl));
        } catch (Exception e) {
            log.warn("写入推荐缓存失败: {}", e.getMessage());
        }
    }
}
