package com.shixu.social.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.BehaviorEvent;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** 推荐服务熔断降级：行为上报尽力而为，推荐服务不可用时直接吞掉，不影响预约/评价主流程 */
@Slf4j
@Component
public class RecommendClientFallbackFactory implements FallbackFactory<RecommendClient> {

    @Override
    public RecommendClient create(Throwable cause) {
        boolean business = cause instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500;
        if (!business) {
            log.warn("推荐服务调用失败，进入熔断降级: {}", cause == null ? "unknown" : cause.getMessage());
        }
        return new RecommendClient() {
            @Override
            public Result<Void> record(BehaviorEvent event) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(null);
            }
        };
    }
}
