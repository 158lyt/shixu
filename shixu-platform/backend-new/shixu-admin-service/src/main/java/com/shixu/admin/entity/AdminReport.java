package com.shixu.admin.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

/** report 集合（管理端读取与处理用） */
@Data
@Document(collection = "report")
public class AdminReport {

    @Id
    private ObjectId id;
    private ObjectId reporterId;
    private String targetType;
    private ObjectId targetId;
    private ObjectId targetOwnerId;
    private TargetSnapshot targetSnapshot;
    private String targetName;
    private String category;
    private String description;
    private List<String> evidenceImages;
    private String status;
    private ObjectId handlerId;
    private String handleResult;
    private String punishAction;
    private LocalDateTime handledAt;
    private String school;
    private String campus;
    private LocalDateTime createdAt;

    @Data
    public static class TargetSnapshot {
        private String title;
        private String excerpt;
        private String image;
    }
}
