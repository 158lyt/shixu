package com.shixu.admin.feign;

import com.shixu.common.Result;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** 推荐服务熔断降级：清理推荐缓存尽力而为，推荐服务不可用时不影响刷新缓存主流程（物品缓存已清） */
@Slf4j
@Component
public class RecommendAdminClientFallbackFactory implements FallbackFactory<RecommendAdminClient> {

    @Override
    public RecommendAdminClient create(Throwable cause) {
        boolean business = cause instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500;
        if (!business) {
            log.warn("推荐服务调用失败，进入熔断降级: {}", cause == null ? "unknown" : cause.getMessage());
        }
        return () -> {
            if (business) {
                throw (FeignException) cause;
            }
            return Result.ok(null);
        };
    }
}
