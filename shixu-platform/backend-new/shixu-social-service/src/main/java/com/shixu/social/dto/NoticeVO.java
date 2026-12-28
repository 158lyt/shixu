package com.shixu.social.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 个人站内消息返回体 */
@Data
public class NoticeVO {
    private String id;
    private String type;
    private String title;
    private String content;
    private String bizType;
    private String bizId;
    private Boolean read;
    private LocalDateTime createdAt;
}
