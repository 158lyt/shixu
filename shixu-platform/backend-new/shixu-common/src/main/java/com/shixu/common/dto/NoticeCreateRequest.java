package com.shixu.common.dto;

import lombok.Data;

/** 内部接口：写一条个人站内消息（由履约社交服务统一落库 notice） */
@Data
public class NoticeCreateRequest {
    private String userId;
    /** MATCH / APPOINT / EVALUATE / SYSTEM */
    private String type;
    private String title;
    private String content;
    /** GOODS / APPOINT / EVALUATE / WANT_BUY / REPORT，与 bizId 成对出现 */
    private String bizType;
    private String bizId;
    private String school;
    private String campus;
}
