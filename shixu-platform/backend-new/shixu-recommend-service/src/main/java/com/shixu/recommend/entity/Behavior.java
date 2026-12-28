package com.shixu.recommend.entity;

import lombok.Data;
import org.bson.types.ObjectId;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/** behavior 集合：浏览、收藏、求购、预约、完成行为，是协同过滤推荐的唯一数据源 */
@Data
@Document(collection = "behavior")
public class Behavior {

    @Id
    private ObjectId id;
    private ObjectId userId;
    private ObjectId goodsId;
    /** VIEW / COLLECT / WANT_BUY / APPOINT / COMPLETE */
    private String type;
    /** 仅 WANT_BUY 使用：求购期望分类 */
    private String category;
    /** 仅 WANT_BUY 使用：求购 id */
    private ObjectId refId;
    /** 仅 VIEW 写入：东八区日期 yyyy-MM-dd，用于按天去重 */
    private String day;
    private String school;
    private String campus;
    private LocalDateTime createdAt;
}
