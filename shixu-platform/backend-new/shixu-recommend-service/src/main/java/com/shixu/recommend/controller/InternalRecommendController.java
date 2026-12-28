package com.shixu.recommend.controller;

import com.shixu.common.Result;
import com.shixu.common.dto.BehaviorEvent;
import com.shixu.recommend.service.BehaviorService;
import com.shixu.recommend.service.RecommendService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 仅供服务间 Feign / 管理端调用（网关不暴露 /internal/**） */
@RestController
@RequestMapping("/internal")
public class InternalRecommendController {

    private final BehaviorService behaviorService;
    private final RecommendService recommendService;

    public InternalRecommendController(BehaviorService behaviorService, RecommendService recommendService) {
        this.behaviorService = behaviorService;
        this.recommendService = recommendService;
    }

    @PostMapping("/behavior")
    public Result<Void> record(@RequestBody BehaviorEvent event) {
        behaviorService.record(event);
        // 除浏览外，新行为（收藏、求购、预约、完成）会改变用户画像，立即失效推荐缓存
        if (event != null && event.getType() != null && !"VIEW".equalsIgnoreCase(event.getType().trim())) {
            recommendService.evictCache();
        }
        return Result.ok();
    }

    /** 刷新推荐缓存（管理端“刷新缓存”、物品状态变更时调用） */
    @PostMapping("/cache/evict")
    public Result<Void> evict() {
        recommendService.evictCache();
        return Result.ok();
    }
}
