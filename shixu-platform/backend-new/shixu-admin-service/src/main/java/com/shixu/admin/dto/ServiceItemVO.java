package com.shixu.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 与服务商服务的 ServiceItemVO 同结构（Feign 反序列化用） */
@Data
public class ServiceItemVO {
    private String id;
    private String merchantId;
    private String merchantName;
    private String category;
    private String name;
    private String description;
    private Number price;
    private String location;
    private String campus;
    private String status;
    private Boolean forcedOff;
    private String offlineReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
