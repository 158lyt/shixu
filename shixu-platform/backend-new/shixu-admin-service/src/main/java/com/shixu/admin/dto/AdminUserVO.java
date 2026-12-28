package com.shixu.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端用户列表项（字段与接口清单 AdminUserVO 一致）：
 * 管理员查看不脱敏，返回完整手机号、学号、真实姓名、校区、楼栋、联系方式，供实名审核弹窗核对；
 * 不返回 passwordHash 和 salt。没填的字段返回空串或 null。
 */
@Data
public class AdminUserVO {
    private String id;
    private String phone;
    private String email;
    private String nickname;
    private String role;
    private String campus;
    private String college;
    private String studentNo;
    private String realName;
    private String building;
    private String contact;
    private String realNameStatus;
    private String realNameRejectReason;
    private String realNameReviewedBy;
    private LocalDateTime realNameReviewedAt;
    private String status;
    private String statusReason;
    private Integer creditScore;
    private LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;
}
