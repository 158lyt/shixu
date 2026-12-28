package com.shixu.merchant.dto;

import lombok.Data;

/** 入驻申请 / 重新提交请求体 */
@Data
public class MerchantApplyRequest {
    private String name;
    private String contact;
    private String licenseImage;
    private String serviceScope;
    private String description;
    private String campus;
}
