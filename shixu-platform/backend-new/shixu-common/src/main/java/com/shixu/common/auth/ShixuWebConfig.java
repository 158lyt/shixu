package com.shixu.common.auth;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.TimeZone;

/** 每个业务服务扫描 com.shixu 包时自动生效的 Web 配置：注册登录态拦截器 + 固定东八区时区 */
@Configuration
public class ShixuWebConfig implements WebMvcConfigurer {

    private final StringRedisTemplate redis;
    private final MongoTemplate mongo;
    private final String internalSecret;

    public ShixuWebConfig(StringRedisTemplate redis, MongoTemplate mongo,
                          @Value("${shixu.internal-secret:}") String internalSecret) {
        this.redis = redis;
        this.mongo = mongo;
        this.internalSecret = internalSecret;
    }

    @PostConstruct
    public void initTimeZone() {
        // MongoDB 把 LocalDateTime 转 BSON Date 时使用 JVM 默认时区，统一固定为东八区
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AuthInterceptor(redis, mongo, internalSecret)).addPathPatterns("/**");
    }
}
