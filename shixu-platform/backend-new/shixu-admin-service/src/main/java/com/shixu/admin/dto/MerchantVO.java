package com.shixu.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 与服务商服务的 MerchantVO 同结构（Feign 反序列化用） */
@Data
public class MerchantVO {
    private String id;
    private String userId;
    private String name;
    private String contact;
    private String licenseImage;
    private String serviceScope;
    private String description;
    private String campus;
    private String status;
    private String adminRemark;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private Double avgScore;
    private Integer evaluateCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
