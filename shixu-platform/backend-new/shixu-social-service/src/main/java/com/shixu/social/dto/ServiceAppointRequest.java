package com.shixu.social.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 服务预约请求体（POST /appoint/service） */
@Data
public class ServiceAppointRequest {
    private String serviceId;
    private LocalDateTime appointTime;
    private String pickupPlace;
    private String remark;
}
