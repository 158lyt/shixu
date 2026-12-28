package com.shixu.social.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

/** appoint 集合：物品预约（SELL / RENT / EXCHANGE / DONATE）与服务预约（SERVICE）共用 */
@Data
@Document(collection = "appoint")
public class Appoint {

    @Id
    private ObjectId id;
    private ObjectId fromUserId;
    private ObjectId toUserId;
    private ObjectId goodsId;
    private ObjectId serviceId;
    private ObjectId merchantId;
    private List<ObjectId> lockGoodsIds;
    private TargetSnapshot targetSnapshot;
    private ExchangeSnapshot exchangeSnapshot;
    private String tradeMode;
    private LocalDateTime appointTime;
    private LocalDateTime originalAppointTime;
    private LocalDateTime rentEndAt;
    private String pickupPlace;
    private String remark;
    private ObjectId exchangeGoodsId;
    private String exchangeItemDesc;
    private Double priceDiff;
    private String donateTo;
    private String status;
    private String stage;
    private Boolean fromConfirmed;
    private Boolean toConfirmed;
    private LocalDateTime fromConfirmedAt;
    private LocalDateTime toConfirmedAt;
    private Boolean returnFromConfirmed;
    private Boolean returnToConfirmed;
    private LocalDateTime returnedAt;
    private LocalDateTime fulfilledAt;
    private LocalDateTime evaluateDeadline;
    private String cancelReason;
    private ObjectId cancelledBy;
    private String cancelledByRole;
    private LocalDateTime cancelledAt;
    private Reschedule reschedule;
    private Boolean activeFlag;
    private String school;
    private String campus;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** 接口清单要求、但数据库设计表未列出的履约展示字段（init.js 校验器允许额外字段） */
    private String reply;
    private String note;
    private LocalDateTime deliveredAt;

    @Data
    public static class TargetSnapshot {
        private String title;
        private String cover;
        private Double price;
        private Double rent;
        private String rentUnit;
        private Double deposit;
    }

    @Data
    public static class ExchangeSnapshot {
        private ObjectId goodsId;
        private String title;
        private String cover;
    }

    @Data
    public static class Reschedule {
        private LocalDateTime proposedTime;
        /** 改期提议的新地点（接口 body 可带 place?，数据库设计未列出，作为附加字段保存） */
        private String proposedPlace;
        private ObjectId proposedBy;
        private String status;
        private LocalDateTime proposedAt;
        private LocalDateTime respondedAt;
    }
}
