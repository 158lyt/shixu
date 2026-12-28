package com.shixu.admin.feign;

import com.shixu.common.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;

@FeignClient(name = "shixu-recommend-service", fallbackFactory = RecommendAdminClientFallbackFactory.class)
public interface RecommendAdminClient {

    /** 管理端“刷新缓存”：清理首页推荐、分类等推荐缓存 */
    @PostMapping("/internal/cache/evict")
    Result<Void> evict();
}
