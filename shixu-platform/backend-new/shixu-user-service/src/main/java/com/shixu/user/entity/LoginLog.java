package com.shixu.user.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/** login_log 集合：每次登录尝试（成功 / 密码错误 / 封禁）都写一条，TTL 180 天由 Mongo 索引清理 */
@Data
@Document(collection = "login_log")
public class LoginLog {

    @Id
    private ObjectId id;
    private ObjectId userId;
    private String phone;
    private Boolean success;
    private String failReason;
    private String ip;
    private String userAgent;
    private LocalDateTime createdAt;
}
