package com.shixu.admin.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/** oper_log 集合：管理员治理操作日志，只追加（action 只能是 13 个枚举值，detail 1–300 字） */
@Data
@Document(collection = "oper_log")
public class OperLog {

    @Id
    private ObjectId id;
    private ObjectId adminId;
    private String action;
    private String targetType;
    private ObjectId targetId;
    private String detail;
    private LocalDateTime createdAt;
}
