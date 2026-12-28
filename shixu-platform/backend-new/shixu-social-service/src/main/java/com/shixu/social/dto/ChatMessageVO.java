package com.shixu.social.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 聊天消息返回体 */
@Data
public class ChatMessageVO {
    private String id;
    private String sessionId;
    private List<String> participants;
    private String senderId;
    private String receiverId;
    private String content;
    private String msgType;
    private Boolean read;
    private LocalDateTime createdAt;
}
