package com.shixu.admin.feign;

import com.shixu.common.ErrorCode;
import com.shixu.common.Result;
import com.shixu.common.dto.GoodsAuditItem;
import com.shixu.common.dto.GoodsBrief;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** 物品服务熔断降级：物品服务不可用时返回 50300，FeignCaller 转成 503 提示；下游 4xx 业务响应原样抛回 */
@Slf4j
@Component
public class GoodsAdminClientFallbackFactory implements FallbackFactory<GoodsAdminClient> {

    private static Result<Void> unavailableVoid() {
        return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
    }

    @Override
    public GoodsAdminClient create(Throwable cause) {
        boolean business = cause instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500;
        if (!business) {
            log.warn("物品服务调用失败，进入熔断降级: {}", cause == null ? "unknown" : cause.getMessage());
        }
        return new GoodsAdminClient() {
            @Override
            public Result<List<GoodsAuditItem>> auditList(String status) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
            }

            @Override
            public Result<GoodsBrief> audit(String id, Map<String, Object> body) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
            }

            @Override
            public Result<GoodsBrief> offline(String id, Map<String, Object> body) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
            }

            @Override
            public Result<Void> evictGoodsCache() {
                if (business) {
                    throw (FeignException) cause;
                }
                return unavailableVoid();
            }
        };
    }
}
