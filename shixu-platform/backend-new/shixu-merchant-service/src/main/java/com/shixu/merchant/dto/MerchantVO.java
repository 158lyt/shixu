package com.shixu.merchant.dto;

import com.shixu.merchant.entity.Merchant;
import lombok.Data;

import java.time.LocalDateTime;

/** 服务商返回体（字段与《拾序-接口清单v1》MerchantVO 一致） */
@Data
public class MerchantVO {
    private String id;
    private String userId;
    private String name;
    private String contact;
    private String licenseImage;
    private String serviceScope;
    private String description;
    private String campus;
    private String status;
    private String adminRemark;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private Double avgScore;
    private Integer evaluateCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static MerchantVO from(Merchant m) {
        MerchantVO v = new MerchantVO();
        v.id = hex(m.getId());
        v.userId = hex(m.getUserId());
        v.name = m.getName();
        v.contact = m.getContact();
        v.licenseImage = m.getLicenseImage();
        v.serviceScope = m.getServiceScope();
        v.description = m.getDescription();
        v.campus = m.getCampus();
        v.status = m.getStatus();
        v.adminRemark = m.getAdminRemark();
        v.reviewedBy = hex(m.getReviewedBy());
        v.reviewedAt = m.getReviewedAt();
        v.avgScore = m.getAvgScore();
        v.evaluateCount = m.getEvaluateCount();
        v.createdAt = m.getCreatedAt();
        v.updatedAt = m.getUpdatedAt();
        return v;
    }

    private static String hex(org.bson.types.ObjectId id) {
        return id == null ? null : id.toHexString();
    }
}
