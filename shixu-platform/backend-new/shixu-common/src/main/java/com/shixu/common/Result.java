package com.shixu.common;

import lombok.Data;

/**
 * 统一返回体：{ code, message, data }
 * code = 0 成功；非 0 时前三位即 HTTP 状态码（如 40301 -> HTTP 403，未实名）。
 */
@Data
public class Result<T> {
    private int code;
    private String message;
    private T data;

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.code = 0;
        r.message = "ok";
        r.data = data;
        return r;
    }

    public static <T> Result<T> fail(int code, String message) {
        Result<T> r = new Result<>();
        r.code = code;
        r.message = message;
        r.data = null;
        return r;
    }
}
