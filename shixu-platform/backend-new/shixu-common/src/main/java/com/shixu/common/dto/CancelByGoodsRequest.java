package com.shixu.common.dto;

import lombok.Data;

/** 内部接口：管理员强制下架物品时，联动取消该物品所有进行中的预约并通知双方 */
@Data
public class CancelByGoodsRequest {
    private String goodsId;
    private String reason;
    /** 执行操作的管理员 id（写 cancelledBy，cancelledByRole = ADMIN） */
    private String adminId;
}
