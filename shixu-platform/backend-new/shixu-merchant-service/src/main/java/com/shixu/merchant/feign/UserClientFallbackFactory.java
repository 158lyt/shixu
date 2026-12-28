package com.shixu.merchant.feign;

import com.shixu.common.ErrorCode;
import com.shixu.common.Result;
import com.shixu.common.dto.RoleChangeRequest;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * 用户服务熔断降级：入驻审核通过时改角色是关键动作，用户服务不可用时返回 50300，
 * 商家服务的 adminAudit 会据此中止，不会出现“店铺已通过但账号角色没改”的不一致。
 */
@Slf4j
@Component
public class UserClientFallbackFactory implements FallbackFactory<UserClient> {

    @Override
    public UserClient create(Throwable cause) {
        boolean business = cause instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500;
        if (!business) {
            log.warn("用户服务调用失败，进入熔断降级: {}", cause == null ? "unknown" : cause.getMessage());
        }
        return (String id, RoleChangeRequest req) -> {
            if (business) {
                throw (FeignException) cause;
            }
            return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, "用户服务暂时不可用，请稍后再试");
        };
    }
}
