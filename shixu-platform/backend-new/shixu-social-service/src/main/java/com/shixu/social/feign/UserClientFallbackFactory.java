package com.shixu.social.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.CreditChangeRequest;
import com.shixu.common.dto.UserBrief;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** 用户服务熔断降级：昵称、信用分等展示信息降级为 null；下游 4xx 业务响应原样抛回 */
@Slf4j
@Component
public class UserClientFallbackFactory implements FallbackFactory<UserClient> {

    @Override
    public UserClient create(Throwable cause) {
        boolean business = cause instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500;
        if (!business) {
            log.warn("用户服务调用失败，进入熔断降级: {}", cause == null ? "unknown" : cause.getMessage());
        }
        return new UserClient() {
            @Override
            public Result<UserBrief> get(String id) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(null);
            }

            @Override
            public Result<List<UserBrief>> batch(List<String> ids) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(new ArrayList<>());
            }

            @Override
            public Result<UserBrief> addCredit(String id, CreditChangeRequest req) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(null);
            }
        };
    }
}
