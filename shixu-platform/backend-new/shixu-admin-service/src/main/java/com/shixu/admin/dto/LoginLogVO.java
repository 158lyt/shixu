package com.shixu.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 登录日志返回体 */
@Data
public class LoginLogVO {
    private String id;
    private String userId;
    private String phone;
    private Boolean success;
    private String failReason;
    private String ip;
    private String userAgent;
    private LocalDateTime createdAt;
}
