package com.shixu.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 敏感词返回体 */
@Data
public class SensitiveWordVO {
    private String id;
    private String word;
    private String category;
    private Boolean enabled;
    private String createdBy;
    private LocalDateTime createdAt;
}
