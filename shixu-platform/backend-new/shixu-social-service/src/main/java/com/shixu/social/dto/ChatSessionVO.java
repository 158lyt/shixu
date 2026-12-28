package com.shixu.social.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 聊天会话返回体（ChatSessionVO + 会话列表附加字段 lastContent / lastTime / unreadCount） */
@Data
public class ChatSessionVO {
    private String sessionId;
    /** 对方 userId */
    private String sellerId;
    /** 对方昵称（服务聊为店铺名） */
    private String sellerName;
    private String goodsId;
    private String goodsTitle;
    private String appointId;
    /** goods / service */
    private String kind;

    // 会话列表附加字段
    private String lastContent;
    private LocalDateTime lastTime;
    private Long unreadCount;
}
