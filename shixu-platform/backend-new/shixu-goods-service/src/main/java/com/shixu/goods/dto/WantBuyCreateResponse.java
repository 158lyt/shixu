package com.shixu.goods.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 发布求购返回：{ id, matchCount, status } */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WantBuyCreateResponse {
    private String id;
    private Long matchCount;
    private String status;
}
