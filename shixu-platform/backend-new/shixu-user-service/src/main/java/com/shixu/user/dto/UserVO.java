package com.shixu.user.dto;

import com.shixu.user.entity.Privacy;
import com.shixu.user.entity.User;
import lombok.Data;

import java.time.LocalDateTime;

/** 用户返回体（字段与《拾序-接口清单v1》UserVO 一致；本人看自己不脱敏） */
@Data
public class UserVO {
    private String id;
    private String phone;
    private String email;
    private String nickname;
    private String avatar;
    private String bio;
    private String school;
    private String campus;
    private String building;
    private String college;
    private String studentNo;
    /** 真实姓名（仅本人可见自己的资料，不脱敏；前端实名认证页回显用） */
    private String realName;
    private String realNameStatus;
    private String realNameRejectReason;
    private LocalDateTime realNameReviewedAt;
    private String contact;
    private Privacy privacy;
    private String role;
    private Integer creditScore;
    private String status;
    private String statusReason;
    /** 由服务商记录派生：NONE / PENDING / APPROVED / REJECTED / SUSPENDED */
    private String merchantStatus;
    private LocalDateTime createdAt;

    public static UserVO from(User u, String merchantStatus) {
        UserVO v = new UserVO();
        v.id = u.getId() == null ? null : u.getId().toHexString();
        v.phone = u.getPhone();
        v.email = u.getEmail();
        v.nickname = u.getNickname();
        v.avatar = u.getAvatar();
        v.bio = u.getBio();
        v.school = u.getSchool();
        v.campus = u.getCampus();
        v.building = u.getBuilding();
        v.college = u.getCollege();
        v.studentNo = u.getStudentNo();
        v.realName = u.getRealName();
        v.realNameStatus = u.getRealNameStatus();
        v.realNameRejectReason = u.getRealNameRejectReason();
        v.realNameReviewedAt = u.getRealNameReviewedAt();
        v.contact = u.getContact();
        v.privacy = u.getPrivacy();
        v.role = u.getRole();
        v.creditScore = u.getCreditScore();
        v.status = u.getStatus();
        v.statusReason = u.getStatusReason();
        v.merchantStatus = merchantStatus;
        v.createdAt = u.getCreatedAt();
        return v;
    }
}
