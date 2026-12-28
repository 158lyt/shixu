package com.shixu.common.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 跨服务传递的物品完整信息（Feign 内部接口返回；字段与 goods 集合基本一致） */
@Data
public class GoodsBrief {
    private String id;
    private String userId;
    private String title;
    private String cover;
    private String category;
    private String condition;
    private String tradeMode;
    private Double price;
    private Double deposit;
    private Double rent;
    private String rentUnit;
    private String exchangeFor;
    private String campus;
    private String school;
    private String building;
    private String pickupPlace;
    private List<String> images;
    private List<String> tags;
    private String description;
    private String status;
    private String auditRemark;
    private Integer viewCount;
    private Integer collectCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
