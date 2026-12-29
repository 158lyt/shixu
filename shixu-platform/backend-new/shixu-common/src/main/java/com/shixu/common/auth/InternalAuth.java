package com.shixu.common.auth;

/** 服务间内部调用约定：Feign 请求统一带 X-Internal-Secret 头，/internal/** 由 AuthInterceptor 校验 */
public final class InternalAuth {
    private InternalAuth() {
    }

    /** 内部调用密钥请求头 */
    public static final String HEADER = "X-Internal-Secret";
    /** 配置项：shixu.internal-secret（各服务 application.yml 可通过环境变量 INTERNAL_SECRET 覆盖） */
    public static final String PROPERTY = "shixu.internal-secret";
}
