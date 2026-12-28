package com.shixu.admin.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.NoticeCreateRequest;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/** 履约社交服务熔断降级：站内通知尽力而为，不可用时直接吞掉，不影响管理操作本身 */
@Slf4j
@Component
public class SocialNoticeClientFallbackFactory implements FallbackFactory<SocialNoticeClient> {

    @Override
    public SocialNoticeClient create(Throwable cause) {
        boolean business = cause instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500;
        if (!business) {
            log.warn("履约社交服务调用失败，进入熔断降级: {}", cause == null ? "unknown" : cause.getMessage());
        }
        return req -> {
            if (business) {
                throw (FeignException) cause;
            }
            return Result.ok(null);
        };
    }
}
