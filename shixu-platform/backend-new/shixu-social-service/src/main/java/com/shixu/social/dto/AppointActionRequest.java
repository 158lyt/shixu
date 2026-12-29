package com.shixu.social.dto;

import lombok.Data;

import java.time.LocalDateTime;

/** 预约动作通用请求体：拒绝 / 取消（reason、reply）、改期（time、place）、回应改期（accept）、履约确认（deliveredAt、note、returnNote、reply） */
@Data
public class AppointActionRequest {
    private String reason;
    private String reply;
    private LocalDateTime time;
    private String place;
    private Boolean accept;
    private LocalDateTime deliveredAt;
    private String note;
    /** 租赁归还阶段前端单独提交的"归还情况"，后端并入 note 保存 */
    private String returnNote;
}
