package com.shixu.social.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

/** report 集合：用户对六类对象的举报及管理员处理结果 */
@Data
@Document(collection = "report")
public class Report {

    @Id
    private ObjectId id;
    private ObjectId reporterId;
    private String targetType;
    private ObjectId targetId;
    private ObjectId targetOwnerId;
    private TargetSnapshot targetSnapshot;
    /** 被举报对象名称（接口清单展示字段 targetName，写入时固化；校验器允许额外字段） */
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
