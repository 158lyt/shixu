package com.shixu.goods.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/** collect 集合：用户与物品的收藏关系（userId + goodsId 唯一） */
@Data
@Document(collection = "collect")
public class Collect {

    @Id
    private ObjectId id;
    private ObjectId userId;
    private ObjectId goodsId;
    private String school;
    private String campus;
    private LocalDateTime createdAt;
}
