package com.shixu.goods.dto;

import lombok.Data;

/** 状态变更请求体：上架/下架传 status；内部接口也复用 */
@Data
public class StatusRequest {
    private String status;
}
