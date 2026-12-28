package com.shixu.goods.service;

import com.shixu.goods.feign.BehaviorGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Set;

/** 物品相关缓存统一失效：热门列表缓存（Redis）+ 推荐服务首页缓存（Feign 通知） */
@Slf4j
@Service
public class GoodsCacheService {

    public static final String PREFIX = "shixu:cache:goods:";

    private final StringRedisTemplate redis;
    private final BehaviorGateway behaviorGateway;

    public GoodsCacheService(StringRedisTemplate redis, BehaviorGateway behaviorGateway) {
        this.redis = redis;
        this.behaviorGateway = behaviorGateway;
    }

    public void evictLocal() {
        try {
            Set<String> keys = redis.keys(PREFIX + "*");
            if (keys != null && !keys.isEmpty()) {
                redis.delete(keys);
            }
        } catch (Exception e) {
            log.warn("清理物品缓存失败: {}", e.getMessage());
        }
    }

    /** 物品状态 / 价格 / 收藏数变化后调用：列表、详情、推荐缓存一起失效 */
    public void evictAll() {
        evictLocal();
        behaviorGateway.evictRecommendCache();
    }
}
