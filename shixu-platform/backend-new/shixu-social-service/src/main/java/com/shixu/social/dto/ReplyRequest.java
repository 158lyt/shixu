package com.shixu.social.dto;

import lombok.Data;

/** 评价回复 / 举报处理等单字段请求体 */
@Data
public class ReplyRequest {
    private String reply;
}
