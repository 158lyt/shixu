package com.shixu.user.dto;

import lombok.Data;

/** 内部接口：调整信用分（评价写入后由履约服务调用，delta = (score − 3) × 2） */
@Data
public class CreditRequest {
    private Integer delta;
}
