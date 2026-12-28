package com.shixu.merchant.dto;

import lombok.Data;

/** 内部接口请求体：管理端服务商审核（status、remark、adminId）与服务项目上下架（status、reason、adminId）、状态变更（status） */
@Data
public class AdminAuditRequest {
    private String status;
    private String remark;
    private String reason;
    private String adminId;
}
