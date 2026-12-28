package com.shixu.goods.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 求购返回体（字段与《拾序-接口清单v1》WantBuyVO 一致） */
@Data
public class WantBuyVO {
    private String id;
    private String userId;
    private String ownerName;
    /** 展示字段，取 keywords[0] */
    private String title;
    private String description;
    private List<String> keywords = new ArrayList<>();
    private String category;
    private String campus;
    private Number expectPrice;
    private String status;
    private String matchedGoodsId;
    private LocalDateTime matchedAt;
    private Long matchCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime closedAt;
}
