package com.shixu.common;

import jakarta.servlet.http.HttpServletRequest;

/** 取客户端信息（登录日志用）：经网关转发后取 X-Forwarded-For 第一段和 User-Agent */
public final class ClientInfo {

    private ClientInfo() {
    }

    public static String ip(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        String ip = null;
        if (xff != null && !xff.isBlank()) {
            ip = xff.split(",")[0].trim();
        }
        if (ip == null || ip.isEmpty()) {
            ip = request.getRemoteAddr();
        }
        if ("0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) {
            ip = "127.0.0.1";
        }
        return truncate(ip, 45);
    }

    public static String userAgent(HttpServletRequest request) {
        return truncate(request.getHeader("User-Agent"), 200);
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }
}
