package com.shixu.common.auth;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 所有 OpenFeign 服务间调用自动带上内部密钥头 X-Internal-Secret，
 * 供对方服务的 AuthInterceptor 校验 /internal/** 请求。
 * 未引入 Feign 的服务（如 user-service）不会加载本配置。
 */
@Configuration
@ConditionalOnClass(name = "feign.RequestInterceptor")
public class InternalFeignConfig {

    private final String internalSecret;

    public InternalFeignConfig(@Value("${shixu.internal-secret:}") String internalSecret) {
        this.internalSecret = internalSecret;
    }

    @Bean
    public RequestInterceptor internalSecretInterceptor() {
        return template -> {
            if (internalSecret != null && !internalSecret.isBlank()
                    && !template.headers().containsKey(InternalAuth.HEADER)) {
                template.header(InternalAuth.HEADER, internalSecret);
            }
        };
    }
}
