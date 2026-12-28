package com.shixu.social.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.BehaviorEvent;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "shixu-recommend-service", fallbackFactory = RecommendClientFallbackFactory.class)
public interface RecommendClient {

    @PostMapping("/internal/behavior")
    Result<Void> record(@RequestBody BehaviorEvent event);
}
