package com.shixu.merchant.dto;

import com.shixu.merchant.entity.ServiceItem;
import lombok.Data;

import java.time.LocalDateTime;

/** 服务项目返回体（字段与《拾序-接口清单v1》ServiceItemVO 一致） */
@Data
public class ServiceItemVO {
    private String id;
    private String merchantId;
    private String merchantName;
    private String category;
    private String name;
    private String description;
    private Number price;
    private String location;
    private String campus;
    private String status;
    private Boolean forcedOff;
    private String offlineReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ServiceItemVO from(ServiceItem s, String merchantName) {
        ServiceItemVO v = new ServiceItemVO();
        v.id = s.getId() == null ? null : s.getId().toHexString();
        v.merchantId = s.getMerchantId() == null ? null : s.getMerchantId().toHexString();
        v.merchantName = merchantName;
        v.category = s.getCategory();
        v.name = s.getName();
        v.description = s.getDescription();
        v.price = num(s.getPrice());
        v.location = s.getLocation();
        v.campus = s.getCampus();
        v.status = s.getStatus();
        v.forcedOff = s.getForcedOff();
        v.offlineReason = s.getOfflineReason();
        v.createdAt = s.getCreatedAt();
        v.updatedAt = s.getUpdatedAt();
        return v;
    }

    public static Number num(Double d) {
        if (d == null) {
            return null;
        }
        if (d == Math.rint(d) && Math.abs(d) < 1e15) {
            return d.longValue();
        }
        return d;
    }
}
