package com.shixu.merchant.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/** service_item 集合：服务商上架的服务项目 */
@Data
@Document(collection = "service_item")
public class ServiceItem {

    @Id
    private ObjectId id;
    private ObjectId merchantId;
    private String category;
    private String name;
    private String description;
    private Double price;
    private String location;
    private String campus;
    private String school;
    private String status;
    private Boolean forcedOff;
    private String offlineReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
