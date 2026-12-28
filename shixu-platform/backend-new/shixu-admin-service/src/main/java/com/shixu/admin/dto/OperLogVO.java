package com.shixu.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 操作日志返回体：operator 为管理员昵称 */
@Data
public class OperLogVO {
    private String id;
    private String adminId;
    private String operator;
    private String action;
    private String targetType;
    private String targetId;
    private String detail;
    private LocalDateTime createdAt;
}
