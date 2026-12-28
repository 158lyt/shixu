package com.shixu.admin.feign;

import com.shixu.admin.dto.MerchantVO;
import com.shixu.admin.dto.ServiceItemVO;
import com.shixu.common.ErrorCode;
import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.ServiceItemBrief;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/** 服务商服务熔断降级：不可用时返回 50300，FeignCaller 转成 503 提示；下游 4xx 业务响应原样抛回 */
@Slf4j
@Component
public class MerchantAdminClientFallbackFactory implements FallbackFactory<MerchantAdminClient> {

    private static final String MSG = "服务商服务暂时不可用，请稍后再试";

    @Override
    public MerchantAdminClient create(Throwable cause) {
        boolean business = cause instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500;
        if (!business) {
            log.warn("服务商服务调用失败，进入熔断降级: {}", cause == null ? "unknown" : cause.getMessage());
        }
        return new MerchantAdminClient() {
            @Override
            public Result<PageResult<MerchantVO>> list(String status, String keyword, Integer page, Integer size) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, MSG);
            }

            @Override
            public Result<MerchantBrief> audit(String id, Map<String, Object> body) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, MSG);
            }

            @Override
            public Result<List<ServiceItemVO>> merchantServices(String merchantId) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, MSG);
            }

            @Override
            public Result<List<ServiceItemVO>> allServices() {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, MSG);
            }

            @Override
            public Result<ServiceItemVO> serviceStatus(String id, Map<String, Object> body) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, MSG);
            }

            @Override
            public Result<MerchantBrief> merchant(String id) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, MSG);
            }

            @Override
            public Result<ServiceItemBrief> service(String id) {
                if (business) {
                    throw (FeignException) cause;
                }
                return Result.fail(ErrorCode.SERVICE_UNAVAILABLE, MSG);
            }
        };
    }
}
