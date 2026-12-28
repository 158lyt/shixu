package com.shixu.goods.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

/** goods 集合：闲置物品（字段与 init.js 校验器一致） */
@Data
@Document(collection = "goods")
public class Goods {

    @Id
    private ObjectId id;
    private ObjectId userId;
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
    private String school;
    private String building;
    private String pickupPlace;
    private List<String> images;
    private List<String> tags;
    private String description;
    private String status;
    private String auditRemark;
    private ObjectId auditedBy;
    private LocalDateTime auditedAt;
    private Integer viewCount;
    private Integer collectCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
