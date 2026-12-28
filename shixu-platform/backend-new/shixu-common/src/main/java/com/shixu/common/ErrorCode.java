package com.shixu.common;

/** 业务错误码：前三位即 HTTP 状态码 */
public final class ErrorCode {
    private ErrorCode() {
    }

    public static final int BAD_REQUEST = 40000;
    public static final int UNAUTHORIZED = 40100;
    public static final int FORBIDDEN = 40300;
    public static final int NOT_REAL_NAME = 40301;
    public static final int ACCOUNT_RESTRICTED = 40302;
    public static final int ACCOUNT_BANNED = 40303;
    public static final int NOT_FOUND = 40400;
    public static final int CONFLICT = 40900;
    public static final int SERVER_ERROR = 50000;
    public static final int SERVICE_UNAVAILABLE = 50300;

    /** 取 HTTP 状态码（非 4xx/5xx 时兜底 500） */
    public static int httpStatus(int code) {
        int s = code / 100;
        return (s >= 400 && s <= 599) ? s : 500;
    }
}
