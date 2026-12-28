package com.shixu.social.dto;

import lombok.Data;

import java.util.List;

/** 提交评价请求体 */
@Data
public class EvaluateRequest {
    private String appointId;
    private Integer score;
    private String content;
    private List<String> images;
}
