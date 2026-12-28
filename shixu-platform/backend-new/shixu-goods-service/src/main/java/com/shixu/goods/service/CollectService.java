package com.shixu.goods.service;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.BehaviorEvent;
import com.shixu.goods.dto.GoodsItemVO;
import com.shixu.goods.entity.Collect;
import com.shixu.goods.entity.Goods;
import com.shixu.goods.feign.BehaviorGateway;
import com.shixu.goods.repository.CollectRepository;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 收藏：收藏 / 取消收藏（幂等）、我的收藏、是否已收藏 */
@Service
public class CollectService {

    private final MongoTemplate mongo;
    private final CollectRepository collectRepository;
    private final GoodsService goodsService;
    private final BehaviorGateway behaviors;
    private final GoodsCacheService cacheService;

    public CollectService(MongoTemplate mongo, CollectRepository collectRepository, GoodsService goodsService,
                          BehaviorGateway behaviors, GoodsCacheService cacheService) {
        this.mongo = mongo;
        this.collectRepository = collectRepository;
        this.goodsService = goodsService;
        this.behaviors = behaviors;
        this.cacheService = cacheService;
    }

    /** 收藏：重复收藏幂等返回当前收藏数；首次收藏写 COLLECT 行为并 collectCount + 1 */
    public Map<String, Object> collect(String goodsId, CurrentUser cu) {
        cu.requireNotAdmin();
        Goods g = goodsService.requireGoods(goodsId);
        ObjectId uid = new ObjectId(cu.getId());
        boolean owner = g.getUserId() != null && g.getUserId().equals(uid);
        if (!owner && !Constants.GOODS_ON_SALE.equals(g.getStatus())) {
            throw BizException.notFound("物品不存在");
        }
        boolean inserted = false;
        Collect c = new Collect();
        c.setUserId(uid);
        c.setGoodsId(g.getId());
        c.setSchool(g.getSchool());
        c.setCampus(g.getCampus());
        c.setCreatedAt(DateTimeUtil.now());
        try {
            collectRepository.insert(c);
            inserted = true;
        } catch (DuplicateKeyException ignored) {
            // 已收藏过：幂等，直接返回当前收藏数
        }
        int count = g.getCollectCount() == null ? 0 : g.getCollectCount();
        if (inserted) {
            mongo.updateFirst(Query.query(Criteria.where("_id").is(g.getId())), new Update().inc("collectCount", 1), "goods");
            count = count + 1;
            if (!owner) {
                BehaviorEvent ev = new BehaviorEvent();
                ev.setUserId(cu.getId());
                ev.setType(Constants.BEHAVIOR_COLLECT);
                ev.setGoodsId(g.getId().toHexString());
                ev.setCategory(g.getCategory());
                ev.setSchool(g.getSchool());
                ev.setCampus(g.getCampus());
                behaviors.record(ev);
            }
            cacheService.evictAll();
        }
        Map<String, Object> res = new HashMap<>();
        res.put("collectCount", Math.max(count, 0));
        return res;
    }

    /** 取消收藏：没有收藏记录时也返回当前收藏数 */
    public Map<String, Object> uncollect(String goodsId, CurrentUser cu) {
        cu.requireNotAdmin();
        if (!ObjectId.isValid(goodsId)) {
            throw BizException.notFound("物品不存在");
        }
        ObjectId gid = new ObjectId(goodsId);
        var result = mongo.remove(Query.query(Criteria.where("userId").is(new ObjectId(cu.getId())).and("goodsId").is(gid)),
                "collect");
        if (result.getDeletedCount() > 0) {
            mongo.updateFirst(Query.query(Criteria.where("_id").is(gid)), new Update().inc("collectCount", -1), "goods");
            Goods fresh = mongo.findById(gid, Goods.class, "goods");
            if (fresh != null && fresh.getCollectCount() != null && fresh.getCollectCount() < 0) {
                mongo.updateFirst(Query.query(Criteria.where("_id").is(gid)), new Update().set("collectCount", 0), "goods");
            }
            cacheService.evictAll();
        }
        Goods fresh = mongo.findById(gid, Goods.class, "goods");
        int count = (fresh == null || fresh.getCollectCount() == null) ? 0 : Math.max(fresh.getCollectCount(), 0);
        Map<String, Object> res = new HashMap<>();
        res.put("collectCount", count);
        return res;
    }

    /** 我的收藏：以物品为主体分页返回，带物品当前状态（已下架/已完成也返回，前端显示为已失效） */
    public PageResult<GoodsItemVO> myCollects(CurrentUser cu, Integer page, Integer size) {
        cu.requireNotAdmin();
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        Criteria criteria = Criteria.where("userId").is(new ObjectId(cu.getId()));
        long total = mongo.count(Query.query(criteria), Collect.class);
        List<Collect> collects = mongo.find(Query.query(criteria)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Collect.class);
        if (collects.isEmpty()) {
            return PageResult.of(List.of(), total, p, s);
        }
        List<ObjectId> gids = collects.stream().map(Collect::getGoodsId).toList();
        Map<ObjectId, Goods> byId = new HashMap<>();
        for (Goods g : mongo.find(Query.query(Criteria.where("_id").in(gids)), Goods.class, "goods")) {
            byId.put(g.getId(), g);
        }
        List<Goods> ordered = new ArrayList<>();
        for (ObjectId gid : gids) {
            Goods g = byId.get(gid);
            if (g != null) {
                ordered.add(g);
            }
        }
        return PageResult.of(goodsService.toItems(ordered), total, p, s);
    }

    /** 当前用户是否已收藏某物品 */
    public Map<String, Object> collected(String goodsId, CurrentUser cu) {
        cu.requireNotAdmin();
        boolean collected = false;
        if (ObjectId.isValid(goodsId)) {
            collected = collectRepository.existsByUserIdAndGoodsId(new ObjectId(cu.getId()), new ObjectId(goodsId));
        }
        Map<String, Object> res = new HashMap<>();
        res.put("collected", collected);
        return res;
    }
}
