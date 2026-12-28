package com.shixu.merchant.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/** merchant 集合：服务商店铺与入驻申请（一个账号只有一条记录） */
@Data
@Document(collection = "merchant")
public class Merchant {

    @Id
    private ObjectId id;
    private ObjectId userId;
    private String name;
    private String contact;
    private String licenseImage;
    private String serviceScope;
    private String description;
    private String campus;
    private String school;
    private String status;
    private String adminRemark;
    private ObjectId reviewedBy;
    private LocalDateTime reviewedAt;
    private Double avgScore;
    private Integer evaluateCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
