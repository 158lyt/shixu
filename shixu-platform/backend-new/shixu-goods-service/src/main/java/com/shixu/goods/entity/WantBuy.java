package com.shixu.goods.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

/** want_buy 集合：求购需求 */
@Data
@Document(collection = "want_buy")
public class WantBuy {

    @Id
    private ObjectId id;
    private ObjectId userId;
    private String description;
    private List<String> keywords;
    private String category;
    private String campus;
    private String school;
    private Double expectPrice;
    private String status;
    private ObjectId matchedGoodsId;
    private LocalDateTime matchedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime closedAt;
}
