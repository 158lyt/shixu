package com.shixu.social.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 物品预约请求体（POST /appoint） */
@Data
public class AppointCreateRequest {
    private String goodsId;
    private LocalDateTime appointTime;
    /** RENT 必填且晚于 appointTime */
    private LocalDateTime rentEndAt;
    private String pickupPlace;
    private String remark;
    /** EXCHANGE：发起方用来交换的本人 ON_SALE 物品 */
    private String exchangeGoodsId;
    /** EXCHANGE：发起方物品的文字描述；与 exchangeGoodsId 至少一项 */
    private String exchangeItemDesc;
    /** EXCHANGE：正数表示发起方补给接收方，负数相反 */
    private Double priceDiff;
    /** DONATE 必填 */
    private String donateTo;
}
