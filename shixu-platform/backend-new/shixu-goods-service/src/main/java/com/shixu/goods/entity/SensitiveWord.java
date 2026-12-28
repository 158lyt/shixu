package com.shixu.goods.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/** sensitive_word 集合：发布内容初筛词库 */
@Data
@Document(collection = "sensitive_word")
public class SensitiveWord {

    @Id
    private ObjectId id;
    private String word;
    private String category;
    private Boolean enabled;
    private ObjectId createdBy;
    private LocalDateTime createdAt;
}
