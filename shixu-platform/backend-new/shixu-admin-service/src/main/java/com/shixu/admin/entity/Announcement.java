package com.shixu.admin.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/** announcement 集合：平台公告（只有 发布 → 撤回，撤回不可恢复） */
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
