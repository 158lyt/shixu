package com.shixu.social.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

/** evaluate 集合：预约完成后的双向评价 */
@Data
@Document(collection = "evaluate")
public class Evaluate {

    @Id
    private ObjectId id;
    private ObjectId appointId;
    private ObjectId fromUserId;
    private ObjectId toUserId;
    private ObjectId goodsId;
    private ObjectId serviceId;
    private ObjectId merchantId;
    private Integer score;
    private String content;
    private List<String> images;
    private String reply;
    private LocalDateTime replyAt;
    private String school;
    private String campus;
    private LocalDateTime createdAt;
}
