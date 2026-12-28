package com.shixu.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 管理端公告返回体：在公开 AnnouncementVO 基础上多 withdrawnBy、withdrawnAt */
@Data
public class AnnouncementAdminVO {
    private String id;
    private String title;
    private String content;
    private String status;
    private String publisherId;
    private String withdrawnBy;
    private LocalDateTime withdrawnAt;
    private LocalDateTime createdAt;
}
