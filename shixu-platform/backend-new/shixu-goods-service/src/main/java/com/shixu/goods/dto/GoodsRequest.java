package com.shixu.goods.dto;

import lombok.Data;

import java.util.List;

/** 发布 / 编辑物品的请求体（字段校验在 GoodsService 中按流转模式分情况处理） */
@Data
public class GoodsRequest {
    private String title;
    private String category;
    private String condition;
    private String tradeMode;
    private Double price;
    private Double deposit;
    private Double rent;
    private String rentUnit;
    private String exchangeFor;
    private String campus;
    private String building;
    private String pickupPlace;
    private List<String> images;
    private List<String> tags;
    private String description;
}
