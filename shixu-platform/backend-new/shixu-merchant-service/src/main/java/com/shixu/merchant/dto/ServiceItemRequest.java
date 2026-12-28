package com.shixu.merchant.dto;

import lombok.Data;

/** 新增 / 编辑服务项目请求体 */
@Data
public class ServiceItemRequest {
    private String category;
    private String name;
    private String description;
    private Double price;
    private String location;
    private String campus;
}
