package com.shixu.common.dto;

import lombok.Data;

/** 内部接口：上报一条用户行为（推荐服务的唯一数据源） */
@Data
public class BehaviorEvent {
    private String userId;
    /** VIEW / COLLECT / WANT_BUY / APPOINT / COMPLETE */
    private String type;
    /** WANT_BUY 时缺省 */
    private String goodsId;
    /** 仅 WANT_BUY 使用：求购期望分类（可为 null） */
    private String category;
    /** 仅 WANT_BUY 使用：求购 id */
    private String refId;
    /** 仅 VIEW 使用：东八区日期 yyyy-MM-dd */
    private String day;
    private String school;
    private String campus;
}
