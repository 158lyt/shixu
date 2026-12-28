package com.shixu.common.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 管理端物品审核列表项（GET /api/admin/goods/audit 的每一项） */
@Data
public class GoodsAuditItem {
    private String id;
    private String title;
    private String cover;
    private String category;
    private String tradeMode;
    private String sellerId;
    private String sellerName;
    private String status;
    private String auditRemark;
    private LocalDateTime createdAt;
    private String description;
}
