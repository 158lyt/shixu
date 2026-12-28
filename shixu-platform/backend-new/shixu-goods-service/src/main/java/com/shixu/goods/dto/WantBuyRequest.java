package com.shixu.goods.dto;

import lombok.Data;

import java.util.List;

/** 发布 / 编辑求购请求体；兼容前端旧字段 title（keywords 缺省时当作唯一关键词） */
@Data
public class WantBuyRequest {
    private String description;
    private List<String> keywords;
    /** 兼容字段：keywords 未传时用 title 作为关键词 */
    private String title;
    private String category;
    private String campus;
    private Double expectPrice;
}
