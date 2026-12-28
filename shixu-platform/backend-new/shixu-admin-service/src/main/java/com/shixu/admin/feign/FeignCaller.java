package com.shixu.admin.feign;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shixu.common.BizException;
import com.shixu.common.ErrorCode;
import com.shixu.common.Result;
import feign.FeignException;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * 统一包装对下游服务的 Feign 调用：
 * 下游返回 4xx/5xx（{code,message,data} 错误体）时，解析出原始 code 与 message 转成 BizException 透传给前端；
 * 下游不可用时返回 503 的人话提示。
 */
@Component
public class FeignCaller {

    private final ObjectMapper objectMapper;

    public FeignCaller(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public <T> T call(Supplier<Result<T>> supplier) {
        Result<T> r;
        try {
            r = supplier.get();
        } catch (FeignException e) {
            int http = e.status();
            String body = null;
            try {
                body = e.contentUTF8();
            } catch (Exception ignored) {
                // 读取错误体失败时走通用提示
            }
            if (body != null && !body.isBlank()) {
                try {
                    JsonNode node = objectMapper.readTree(body);
                    int code = node.path("code").asInt(http > 0 ? http * 100 : ErrorCode.SERVER_ERROR);
                    String msg = node.path("message").asText(null);
                    if (msg != null && !msg.isBlank()) {
                        throw new BizException(code, msg);
                    }
                } catch (BizException be) {
                    throw be;
                } catch (Exception ignored) {
                    // 非 JSON 错误体
                }
            }
            if (http == 404) {
                throw new BizException(ErrorCode.NOT_FOUND, "数据不存在");
            }
            if (http == 409) {
                throw new BizException(ErrorCode.CONFLICT, "数据状态冲突，请刷新后重试");
            }
            if (http == 400) {
                throw new BizException(ErrorCode.BAD_REQUEST, "请求参数不正确");
            }
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "服务暂时不可用，请稍后再试");
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "服务暂时不可用，请稍后再试");
        }
        if (r == null) {
            throw new BizException(ErrorCode.SERVER_ERROR, "服务无响应，请稍后再试");
        }
        if (r.getCode() != 0) {
            throw new BizException(r.getCode() <= 0 ? ErrorCode.SERVER_ERROR : r.getCode(),
                    r.getMessage() == null ? "操作失败" : r.getMessage());
        }
        return r.getData();
    }
}
