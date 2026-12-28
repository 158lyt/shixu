package com.shixu.common.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 跨服务传递的服务项目信息（Feign 内部接口返回） */
@Data
public class ServiceItemBrief {
    private String id;
    private String merchantId;
    private String merchantName;
    private String category;
    private String name;
    private String description;
    private Double price;
    private String location;
    private String campus;
    private String school;
    private String status;
    private Boolean forcedOff;
    private String offlineReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
