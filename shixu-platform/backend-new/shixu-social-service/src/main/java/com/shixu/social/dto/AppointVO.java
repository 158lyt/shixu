package com.shixu.social.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 预约返回体（字段与《拾序-接口清单v1》AppointVO 一致） */
@Data
public class AppointVO {
    private String id;
    private String fromUserId;
    private String toUserId;
    private String goodsId;
    private String serviceId;
    private String merchantId;
    private List<String> lockGoodsIds;
    private TargetSnapshotVO targetSnapshot;
    private String tradeMode;
    private LocalDateTime appointTime;
    private LocalDateTime originalAppointTime;
    private LocalDateTime rentEndAt;
    private String pickupPlace;
    private String remark;
    private String exchangeGoodsId;
    private String exchangeItemDesc;
    private Number priceDiff;
    private String donateTo;
    private String status;
    private String stage;
    private Boolean fromConfirmed;
    private Boolean toConfirmed;
    private Boolean returnFromConfirmed;
    private Boolean returnToConfirmed;
    private LocalDateTime returnedAt;
    private LocalDateTime fulfilledAt;
    private LocalDateTime evaluateDeadline;
    private String cancelReason;
    private String cancelledBy;
    private String cancelledByRole;
    private LocalDateTime cancelledAt;
    private RescheduleVO reschedule;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // 展示字段
    private String other;
    private String goodsTitle;
    private String serviceName;
    private String merchantName;
    private String reply;
    private String kind;
    private Boolean isService;
    private String chatSessionId;
    private FulfillmentVO fulfillment;

    @Data
    public static class TargetSnapshotVO {
        private String title;
        private String cover;
        private Number price;
        private Number rent;
        private String rentUnit;
        private Number deposit;
    }

    @Data
    public static class RescheduleVO {
        private LocalDateTime proposedTime;
        private String proposedPlace;
        /** 与 proposedPlace 同值：前端页面读取的是 reschedule.place */
        private String place;
        private String proposedBy;
        private String status;
        private LocalDateTime proposedAt;
        private LocalDateTime respondedAt;
    }

    @Data
    public static class FulfillmentVO {
        private String tradeMode;
        private LocalDateTime deliveredAt;
        private String note;
        private LocalDateTime returnedAt;
        private LocalDateTime fulfilledAt;
        private LocalDateTime evaluateDeadline;
        private String exchangeGoodsId;
        private String exchangeItemDesc;
        private Number priceDiff;
        private String donateTo;
        private String reply;
        private ExchangeSnapshotVO exchangeSnapshot;
    }

    @Data
    public static class ExchangeSnapshotVO {
        private String goodsId;
        private String title;
        private String cover;
    }
}
