package com.shixu.social.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/** notice 集合：个人站内消息（公告在 announcement 集合，不写入这里） */
@Data
@Document(collection = "notice")
public class Notice {

    @Id
    private ObjectId id;
    private ObjectId userId;
    private String type;
    private String title;
    private String content;
    private String bizType;
    private ObjectId bizId;
    private Boolean read;
    private String school;
    private String campus;
    private LocalDateTime createdAt;
}
