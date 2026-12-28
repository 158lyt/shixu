package com.shixu.social.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

/** chat_record 集合：一对一私聊消息；sessionId = 两个 userId 字典序排序后用 _ 拼接（49 位） */
@Data
@Document(collection = "chat_record")
public class ChatRecord {

    @Id
    private ObjectId id;
    private String sessionId;
    private List<ObjectId> participants;
    private ObjectId senderId;
    private ObjectId receiverId;
    private String content;
    private String msgType;
    private Boolean read;
    private String school;
    private String campus;
    private LocalDateTime createdAt;
}
