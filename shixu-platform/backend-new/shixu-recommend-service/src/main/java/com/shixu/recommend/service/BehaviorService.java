package com.shixu.recommend.service;

import com.shixu.common.BizException;
import com.shixu.common.Constants;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.dto.BehaviorEvent;
import com.shixu.recommend.entity.Behavior;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.Set;

/** 行为采集：写入 behavior 集合；VIEW 同一人同一物品每天只记一条 */
@Service
public class BehaviorService {

    private static final Set<String> TYPES = Set.of("VIEW", "COLLECT", "WANT_BUY", "APPOINT", "COMPLETE");

    private final MongoTemplate mongo;

    public BehaviorService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public void record(BehaviorEvent ev) {
        if (ev == null || !hasText(ev.getUserId()) || !ObjectId.isValid(ev.getUserId())) {
            throw BizException.badRequest("userId 不能为空");
        }
        String type = ev.getType() == null ? null : ev.getType().trim().toUpperCase();
        if (type == null || !TYPES.contains(type)) {
            throw BizException.badRequest("行为类型不正确");
        }
        ObjectId gid = (hasText(ev.getGoodsId()) && ObjectId.isValid(ev.getGoodsId().trim()))
                ? new ObjectId(ev.getGoodsId().trim()) : null;
        if (!"WANT_BUY".equals(type) && gid == null) {
            throw BizException.badRequest("goodsId 不能为空");
        }
        Behavior b = new Behavior();
        b.setUserId(new ObjectId(ev.getUserId()));
        b.setType(type);
        if ("WANT_BUY".equals(type)) {
            // WANT_BUY：goodsId 缺省，category 为求购期望分类，refId 指向求购记录
            b.setCategory(hasText(ev.getCategory()) ? ev.getCategory().trim() : null);
            b.setRefId(hasText(ev.getRefId()) && ObjectId.isValid(ev.getRefId().trim())
                    ? new ObjectId(ev.getRefId().trim()) : null);
        } else {
            b.setGoodsId(gid);
        }
        if ("VIEW".equals(type)) {
            b.setDay(hasText(ev.getDay()) ? ev.getDay().trim() : DateTimeUtil.today());
            boolean exists = mongo.exists(Query.query(Criteria.where("userId").is(b.getUserId())
                    .and("goodsId").is(gid).and("type").is("VIEW").and("day").is(b.getDay())), "behavior");
            if (exists) {
                return;
            }
        }
        b.setSchool(hasText(ev.getSchool()) ? truncate(ev.getSchool().trim(), 30) : Constants.SCHOOL);
        b.setCampus(Constants.isValidCampus(ev.getCampus()) ? ev.getCampus() : "HANGKONG");
        b.setCreatedAt(DateTimeUtil.now());
        try {
            mongo.insert(b, "behavior");
        } catch (DuplicateKeyException ignored) {
            // uk_view_daily 唯一索引兜底：当天已记过 VIEW
        }
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String truncate(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }
}
