package com.shixu.social.feign;

import com.shixu.common.ErrorCode;
import com.shixu.common.Result;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.common.dto.StatusChangeRequest;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 物品服务熔断降级：
 *  - 查物品 / 改物品状态是预约流程的关键数据，降级返回 50300，调用方据此中止操作并提示“物品服务暂时不可用”
 *  - 批量查物品只用于展示（评价的 goodsTitle），降级为空列表
 */
@Slf4j
@Component
public class GoodsClientFallbackFactory implements FallbackFactory<GoodsClient> {

    @Override
    public GoodsClient create(Throwable cause) {
        boolean business = cause instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500;
        if (!business) {
            log.warn("物品服务调用失败，进入熔断降级: {}", cause == null ? "unknown" : cause.getMessage());
        }
        return new GoodsClient() {
            @Override
            public Result<GoodsBrief> get(String id) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
            }

            @Override
            public Result<List<GoodsBrief>> batch(List<String> ids) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(new ArrayList<>());
            }

            @Override
            public Result<GoodsBrief> changeStatus(String id, StatusChangeRequest req) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
            }
        };
    }
}
