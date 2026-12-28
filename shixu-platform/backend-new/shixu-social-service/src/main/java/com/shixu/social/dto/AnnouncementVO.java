package com.shixu.social.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 平台公告返回体（公开接口只返回 PUBLISHED） */
@Data
public class AnnouncementVO {
    private String id;
    private String title;
    private String content;
    private String status;
    private String publisherId;
    private LocalDateTime createdAt;
}
