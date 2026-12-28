package com.shixu.common.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 内部接口：变更物品状态（{ "status": "RESERVED" } 等） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StatusChangeRequest {
    private String status;
}
