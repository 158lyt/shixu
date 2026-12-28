package com.shixu.recommend.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.GoodsBrief;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 物品服务熔断降级：推荐服务拿不到候选物品时返回空列表，
 * 由 RecommendService 降级返回 { strategy: HOT, items: [] }，页面不白屏。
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
            public Result<List<Map<String, Object>>> candidates(Integer limit) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(new ArrayList<>());
            }

            @Override
            public Result<List<GoodsBrief>> batch(List<String> ids) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(new ArrayList<>());
            }
        };
    }
}
