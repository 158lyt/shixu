package com.shixu.common;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** 时间约定：统一东八区（Asia/Shanghai），输出 yyyy-MM-dd HH:mm:ss */
public final class DateTimeUtil {

    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    public static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private DateTimeUtil() {
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(ZONE).withNano(0);
    }

    public static String format(LocalDateTime t) {
        return t == null ? "" : FMT.format(t);
    }

    /** 东八区日期 yyyy-MM-dd（用于 VIEW 行为按天去重、按天统计） */
    public static String day(LocalDateTime t) {
        return DAY_FMT.format(t);
    }

    public static String today() {
        return day(now());
    }
}
