package com.shixu.common.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 内部接口：调整信用分（delta = (score − 3) × 2，由用户服务截断在 0–150） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreditChangeRequest {
    private Integer delta;
}
