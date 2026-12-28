package com.shixu.social.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/** announcement 集合：平台公告（由管理服务发布 / 撤回，这里只读 PUBLISHED 的列表） */
@Data
@Document(collection = "announcement")
public class Announcement {

    @Id
    private ObjectId id;
    private String title;
    private String content;
    private String status;
    private ObjectId publisherId;
    private ObjectId withdrawnBy;
    private LocalDateTime withdrawnAt;
    private LocalDateTime createdAt;
}
