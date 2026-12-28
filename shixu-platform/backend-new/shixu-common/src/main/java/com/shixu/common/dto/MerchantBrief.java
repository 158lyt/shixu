package com.shixu.common.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 跨服务传递的服务商（店铺）信息（Feign 内部接口返回） */
@Data
public class MerchantBrief {
    private String id;
    private String userId;
    private String name;
    private String contact;
    private String licenseImage;
    private String serviceScope;
    private String description;
    private String campus;
    private String school;
    private String status;
    private String adminRemark;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private Double avgScore;
    private Integer evaluateCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
