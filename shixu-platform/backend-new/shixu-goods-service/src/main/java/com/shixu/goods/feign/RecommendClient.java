package com.shixu.goods.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.BehaviorEvent;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/** 调用推荐匹配服务的内部接口：上报用户行为、失效推荐缓存 */
@FeignClient(name = "shixu-recommend-service", fallbackFactory = RecommendClientFallbackFactory.class)
public interface RecommendClient {

    @PostMapping("/internal/behavior")
    Result<Void> record(@RequestBody BehaviorEvent event);

    @PostMapping("/internal/cache/evict")
    Result<Void> evict();
}
