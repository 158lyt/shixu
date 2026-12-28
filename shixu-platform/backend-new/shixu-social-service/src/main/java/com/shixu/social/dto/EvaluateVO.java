package com.shixu.social.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 评价返回体（字段与《拾序-接口清单v1》EvaluateVO 一致） */
@Data
public class EvaluateVO {
    private String id;
    private String appointId;
    private String fromUserId;
    private String fromNickname;
    /** 评价人昵称（物品详情页评价列表读取此字段，与 fromNickname 同值） */
    private String reviewerName;
    private String toUserId;
    private String goodsId;
    private String serviceId;
    private String merchantId;
    private Integer score;
    private String content;
    private List<String> images = new ArrayList<>();
    private String reply;
    private LocalDateTime replyAt;
    private String school;
    private String campus;
    private LocalDateTime createdAt;
    private String goodsTitle;
    private String serviceName;
}
