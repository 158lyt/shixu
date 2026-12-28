package com.shixu.user.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/** user 集合：学生 / 服务商账号 / 管理员统一账号（字段与 init.js 校验器一致） */
@Data
@Document(collection = "user")
public class User {

    @Id
    private ObjectId id;
    private String phone;
    private String passwordHash;
    private String salt;
    private String nickname;
    private String email;
    private String wechatOpenId;
    private String bio;
    private String avatar;
    private String school;
    private String campus;
    private String building;
    private String college;
    private String studentNo;
    private String realName;
    private String realNameStatus;
    private String realNameRejectReason;
    private ObjectId realNameReviewedBy;
    private LocalDateTime realNameReviewedAt;
    private String contact;
    private Privacy privacy;
    private String role;
    private Integer creditScore;
    private String status;
    private String statusReason;
    private ObjectId statusUpdatedBy;
    private LocalDateTime statusUpdatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;
    private LocalDateTime updatedAt;
}
