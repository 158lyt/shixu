package com.shixu.common.dto;

import lombok.Data;

/** 内部接口：重算店铺平均分与评价数（服务评价写入后由履约社交服务调用） */
@Data
public class ScoreUpdateRequest {
    private Double avgScore;
    private Integer evaluateCount;
}
