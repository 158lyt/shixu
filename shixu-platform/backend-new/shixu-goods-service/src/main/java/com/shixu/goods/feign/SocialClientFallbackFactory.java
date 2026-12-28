package com.shixu.goods.feign;

import com.shixu.common.ErrorCode;
import com.shixu.common.Result;
import com.shixu.common.dto.CancelByGoodsRequest;
import com.shixu.common.dto.NoticeCreateRequest;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * 履约社交服务熔断降级：
 *  - 站内消息、联动取消预约属于尽力而为，降级为成功（只丢通知）
 *  - 查有效预约是下架/可下架判断的关键数据，降级返回 50300，调用方会提示“预约服务暂时不可用”
 */
@Slf4j
@Component
public class SocialClientFallbackFactory implements FallbackFactory<SocialClient> {

    @Override
    public SocialClient create(Throwable cause) {
        boolean business = cause instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500;
        if (!business) {
            log.warn("履约社交服务调用失败，进入熔断降级: {}", cause == null ? "unknown" : cause.getMessage());
        }
        return new SocialClient() {
            @Override
            public Result<Void> createNotice(NoticeCreateRequest req) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(null);
            }

            @Override
            public Result<Boolean> hasActiveAppoint(String goodsId) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, "预约服务暂时不可用，请稍后再试");
            }

            @Override
            public Result<Void> cancelByGoods(CancelByGoodsRequest req) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.ok(null);
            }
        };
    }
}
