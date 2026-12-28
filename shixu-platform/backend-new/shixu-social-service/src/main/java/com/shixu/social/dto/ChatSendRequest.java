package com.shixu.social.dto;

import lombok.Data;

/** 发送消息请求体：{ sessionId, content, msgType? } 与 { receiverId, content, msgType?, goodsId? } 两种写法都支持 */
@Data
public class ChatSendRequest {
    private String sessionId;
    private String receiverId;
    private String content;
    private String msgType;
    private String goodsId;
}
