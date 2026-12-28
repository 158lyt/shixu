package com.shixu.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 公开接口标记：无需登录即可访问（对应接口清单里的「公开」接口）。
 * 可以标在 Controller 方法或整个 Controller 类上；带了有效 token 时仍然会识别当前用户。
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface PublicApi {
}
