package com.shixu.common;

import java.util.Set;

/** 与《拾序-数据库设计.md》《init.js》校验器一致的公共常量与枚举 */
public final class Constants {

    private Constants() {
    }

    public static final String SCHOOL = "成都信息工程大学";
    public static final Set<String> CAMPUSES = Set.of("HANGKONG", "LONGQUAN");

    public static final String ROLE_STUDENT = "STUDENT";
    public static final String ROLE_MERCHANT = "MERCHANT";
    public static final String ROLE_ADMIN = "ADMIN";

    public static final String USER_NORMAL = "NORMAL";
    public static final String USER_LIMITED = "LIMITED";
    public static final String USER_BANNED = "BANNED";

    public static final String REALNAME_NONE = "NONE";
    public static final String REALNAME_PENDING = "PENDING";
    public static final String REALNAME_APPROVED = "APPROVED";
    public static final String REALNAME_REJECTED = "REJECTED";

    public static final String GOODS_PENDING = "PENDING";
    public static final String GOODS_ON_SALE = "ON_SALE";
    public static final String GOODS_RESERVED = "RESERVED";
    public static final String GOODS_COMPLETED = "COMPLETED";
    public static final String GOODS_OFFLINE = "OFFLINE";
    public static final String GOODS_REJECTED = "REJECTED";

    public static final String APPOINT_PENDING = "PENDING";
    public static final String APPOINT_CONFIRMED = "CONFIRMED";
    public static final String APPOINT_COMPLETED = "COMPLETED";
    public static final String APPOINT_CANCELLED = "CANCELLED";
    public static final String APPOINT_EXPIRED = "EXPIRED";

    public static final String NOTICE_MATCH = "MATCH";
    public static final String NOTICE_APPOINT = "APPOINT";
    public static final String NOTICE_EVALUATE = "EVALUATE";
    public static final String NOTICE_SYSTEM = "SYSTEM";

    public static final String BIZ_GOODS = "GOODS";
    public static final String BIZ_APPOINT = "APPOINT";
    public static final String BIZ_EVALUATE = "EVALUATE";
    public static final String BIZ_WANT_BUY = "WANT_BUY";
    public static final String BIZ_REPORT = "REPORT";

    public static final String MERCHANT_NONE = "NONE";
    public static final String MERCHANT_PENDING = "PENDING";
    public static final String MERCHANT_APPROVED = "APPROVED";
    public static final String MERCHANT_REJECTED = "REJECTED";
    public static final String MERCHANT_SUSPENDED = "SUSPENDED";

    public static final String BEHAVIOR_VIEW = "VIEW";
    public static final String BEHAVIOR_COLLECT = "COLLECT";
    public static final String BEHAVIOR_WANT_BUY = "WANT_BUY";
    public static final String BEHAVIOR_APPOINT = "APPOINT";
    public static final String BEHAVIOR_COMPLETE = "COMPLETE";

    public static boolean isValidCampus(String campus) {
        return campus != null && CAMPUSES.contains(campus);
    }

    /** 是否 24 位十六进制 ObjectId 字符串 */
    public static boolean isObjectId(String s) {
        return s != null && s.matches("^[0-9a-fA-F]{24}$");
    }
}
