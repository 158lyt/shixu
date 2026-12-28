package com.shixu.social.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.ScoreUpdateRequest;
import com.shixu.common.dto.ServiceItemBrief;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** 服务商服务熔断降级：店铺名、服务名只用于展示，降级为 null；店均分回写尽力而为 */
@Slf4j
@Component
public class MerchantClientFallbackFactory implements FallbackFactory<MerchantClient> {

    @Override
    public MerchantClient create(Throwable cause) {
        boolean business = cause instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500;
        if (!business) {
            log.warn("服务商服务调用失败，进入熔断降级: {}", cause == null ? "unknown" : cause.getMessage());
        }
        return new MerchantClient() {
            @Override
            public Result<MerchantBrief> merchant(String id) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(null);
            }

            @Override
            public Result<MerchantBrief> merchantByUser(String userId) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(null);
            }

            @Override
            public Result<Void> updateScore(String id, ScoreUpdateRequest req) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(null);
            }

            @Override
            public Result<ServiceItemBrief> service(String id) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(null);
            }

            @Override
            public Result<List<ServiceItemBrief>> serviceBatch(List<String> ids) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(new ArrayList<>());
            }
        };
    }
}
