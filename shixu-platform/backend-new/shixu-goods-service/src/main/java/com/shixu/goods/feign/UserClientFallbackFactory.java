package com.shixu.goods.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.UserBrief;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户服务熔断降级：不可用时卖家昵称/信用分降级为 null，物品列表与详情仍能正常返回。
 * 下游返回的 4xx 属于业务响应（如 404），原样抛回给调用方，不当作降级处理。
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
        };
    }
}
