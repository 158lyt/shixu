package com.shixu.goods.dto;

import lombok.Data;

/** 内部接口：管理端物品审核（ON_SALE / REJECTED + reason）与强制下架（reason + adminId） */
@Data
public class AuditRequest {
    private String status;
    private String reason;
    private String adminId;
}
