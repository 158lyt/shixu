package com.shixu.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * 网关安全过滤：
 *  - 禁止外部经网关访问内部接口（/api/internal/** 或路径中包含 /internal 的请求）
 *  - 禁止路径中带 ..、反斜杠、编码穿越等可能被下游 Tomcat 归一化后指向 /internal/** 的请求
 */
@Component
public class InternalPathBlockFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String rawPath = exchange.getRequest().getURI().getRawPath();
        String decoded;
        try {
            // 解码 %2e%2e、%2f 等编码后再判断；解码失败按原文判断
            decoded = URLDecoder.decode(rawPath, StandardCharsets.UTF_8);
        } catch (Exception e) {
            decoded = rawPath;
        }
        String lower = decoded == null ? "" : decoded.toLowerCase();
        boolean blocked = decoded == null
                || lower.contains("..")
                || decoded.contains("\\")
                || decoded.contains("//")
                || lower.contains("/internal")
                || (rawPath != null && rawPath.toLowerCase().contains("%2e"))
                || (rawPath != null && rawPath.toLowerCase().contains("%5c"));
        if (!blocked) {
            return chain.filter(exchange);
        }
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.FORBIDDEN);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body = "{\"code\":40300,\"message\":\"非法请求路径\",\"data\":null}".getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(body);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        // 尽量早于路由转发执行
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
