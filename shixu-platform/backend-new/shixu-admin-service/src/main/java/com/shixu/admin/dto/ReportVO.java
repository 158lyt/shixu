package com.shixu.admin.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 举报返回体（字段与《拾序-接口清单v1》ReportVO 一致） */
@Data
public class ReportVO {
    private String id;
    private String reporterId;
    private String reporter;
    private String targetType;
    private String targetId;
    private String targetTitle;
    private String targetName;
    private TargetSnapshotVO targetSnapshot;
    private String category;
    private String description;
    private List<String> evidenceImages;
    private String status;
    private String handleResult;
    private String punishAction;
    private LocalDateTime handledAt;
    private LocalDateTime createdAt;

    @Data
    public static class TargetSnapshotVO {
        private String title;
        private String excerpt;
        private String image;
    }
}
