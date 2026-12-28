package com.shixu.social.dto;

import lombok.Data;

import java.util.List;

/** 举报请求体：归属人与对象快照由后端按 targetType 查询固化，不信任前端传值 */
@Data
public class ReportRequest {
    private String targetType;
    private String targetId;
    private String category;
    private String description;
    private List<String> evidenceImages;
}
