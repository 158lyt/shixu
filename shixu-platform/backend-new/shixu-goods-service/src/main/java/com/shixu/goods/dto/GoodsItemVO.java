package com.shixu.goods.dto;

import com.shixu.common.dto.UserBrief;
import com.shixu.goods.entity.Goods;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 物品列表项（字段与《拾序-接口清单v1》GoodsItemVO 一致） */
@Data
public class GoodsItemVO {
    private String id;
    private String userId;
    private String title;
    private String cover;
    private String category;
    private String condition;
    private String tradeMode;
    private Number price;
    private Number deposit;
    private Number rent;
    private String rentUnit;
    private String exchangeFor;
    private String campus;
    private String building;
    private String pickupPlace;
    private List<String> tags;
    private String status;
    private String auditRemark;
    private Integer viewCount;
    private Integer collectCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String sellerName;
    private Integer sellerCredit;

    /** 整数金额输出为整数（25 而不是 25.0），小数保持原样 */
    public static Number num(Double d) {
        if (d == null) {
            return null;
        }
        if (d == Math.rint(d) && Math.abs(d) < 1e15) {
            return d.longValue();
        }
        return d;
    }

    public static GoodsItemVO from(Goods g, UserBrief seller) {
        GoodsItemVO v = new GoodsItemVO();
        v.id = g.getId() == null ? null : g.getId().toHexString();
        v.userId = g.getUserId() == null ? null : g.getUserId().toHexString();
        v.title = g.getTitle();
        v.cover = (g.getImages() != null && !g.getImages().isEmpty()) ? g.getImages().get(0) : "";
        v.category = g.getCategory();
        v.condition = g.getCondition();
        v.tradeMode = g.getTradeMode();
        v.price = num(g.getPrice());
        v.deposit = num(g.getDeposit());
        v.rent = num(g.getRent());
        v.rentUnit = g.getRentUnit();
        v.exchangeFor = g.getExchangeFor();
        v.campus = g.getCampus();
        v.building = g.getBuilding();
        v.pickupPlace = g.getPickupPlace();
        v.tags = g.getTags() == null ? new ArrayList<>() : g.getTags();
        v.status = g.getStatus();
        v.auditRemark = g.getAuditRemark();
        v.viewCount = g.getViewCount();
        v.collectCount = g.getCollectCount();
        v.createdAt = g.getCreatedAt();
        v.updatedAt = g.getUpdatedAt();
        v.sellerName = seller == null ? null : seller.getNickname();
        v.sellerCredit = seller == null ? null : seller.getCreditScore();
        return v;
    }
}
