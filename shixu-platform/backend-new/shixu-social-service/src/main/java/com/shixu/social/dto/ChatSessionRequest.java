package com.shixu.social.dto;

import lombok.Data;

/** 建立 / 复用聊天会话请求体（goodsId 与 peerId 传一个） */
@Data
public class ChatSessionRequest {
    private String goodsId;
    private String peerId;
}
