package com.shixu.social.support;

import org.bson.types.ObjectId;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 履约社交服务的小工具 */
public final class Util {

    private static final DateTimeFormatter MIN_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private Util() {
    }

    public static String hex(ObjectId id) {
        return id == null ? null : id.toHexString();
    }

    public static ObjectId oid(String s) {
        return (s != null && ObjectId.isValid(s)) ? new ObjectId(s) : null;
    }

    /** 整数金额输出为整数（25 而不是 25.0） */
    public static Number num(Double d) {
        if (d == null) {
            return null;
        }
        if (d == Math.rint(d) && Math.abs(d) < 1e15) {
            return d.longValue();
        }
        return d;
    }

    public static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    public static String trim(String s) {
        return s == null ? null : s.trim();
    }

    public static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }

    /** 会话 ID：两个 userId 字典序排序后用 _ 拼接（正好 49 位） */
    public static String sessionId(String a, String b) {
        if (a == null || b == null) {
            return null;
        }
        return a.compareTo(b) <= 0 ? a + "_" + b : b + "_" + a;
    }

    /** 解析会话 ID 得到双方 userId；格式不对返回 null */
    public static String[] parseSessionId(String sessionId) {
        if (sessionId == null || sessionId.length() != 49 || sessionId.charAt(24) != '_') {
            return null;
        }
        String a = sessionId.substring(0, 24);
        String b = sessionId.substring(25);
        if (!ObjectId.isValid(a) || !ObjectId.isValid(b)) {
            return null;
        }
        return new String[]{a, b};
    }

    /** 时间给通知文案用：yyyy-MM-dd HH:mm */
    public static String fmt(LocalDateTime t) {
        return t == null ? "" : MIN_FMT.format(t);
    }
}
