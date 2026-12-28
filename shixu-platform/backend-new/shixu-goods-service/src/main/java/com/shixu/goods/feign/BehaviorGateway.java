package com.shixu.goods.feign;

import com.shixu.common.dto.BehaviorEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** 行为上报与推荐缓存失效：尽力而为，推荐服务不可用时只记日志，不影响主流程 */
@Slf4j
@Component
public class BehaviorGateway {

    private final RecommendClient recommendClient;

    public BehaviorGateway(RecommendClient recommendClient) {
        this.recommendClient = recommendClient;
    }

    public void record(BehaviorEvent event) {
        try {
            recommendClient.record(event);
        } catch (Exception e) {
            log.warn("上报行为失败 type={}: {}", event.getType(), e.getMessage());
        }
    }

    public void evictRecommendCache() {
        try {
            recommendClient.evict();
        } catch (Exception e) {
            log.warn("失效推荐缓存失败: {}", e.getMessage());
        }
    }
}
