package com.shixu.admin.dto;

import lombok.Data;

/** 管理后台各类请求体（集中放在一个类里，避免大量零散小文件） */
public final class AdminRequests {

    private AdminRequests() {
    }

    /** PUT /admin/user/{id}/verify：verifyStatus = APPROVED / REJECTED */
    @Data
    public static class VerifyRequest {
        private String verifyStatus;
        private String remark;
    }

    /** POST /admin/user/{id}/warn */
    @Data
    public static class WarnRequest {
        private String remark;
    }

    /** PUT /admin/user/{id}/status：accountStatus = NORMAL / LIMITED / BANNED */
    @Data
    public static class AccountStatusRequest {
        private String accountStatus;
        private String remark;
    }

    /** PUT /admin/merchant/{id}/audit：status = APPROVED / REJECTED / SUSPENDED */
    @Data
    public static class MerchantAuditRequest {
        private String status;
        private String remark;
    }

    /** PUT /admin/goods/{id}/audit：status = ON_SALE / REJECTED */
    @Data
    public static class GoodsAuditRequest {
        private String status;
        private String reason;
    }

    /** PUT /admin/goods/{id}/offline */
    @Data
    public static class OfflineRequest {
        private String reason;
    }

    /** PUT /admin/report/{id}：action = RESOLVED / DISMISSED，punishAction 选填 */
    @Data
    public static class ReportHandleRequest {
        private String action;
        private String result;
        private String punishAction;
    }

    /** POST /admin/notice */
    @Data
    public static class NoticeRequest {
        private String title;
        private String content;
    }

    /** PUT /admin/service/{id}/status：status = ON / OFF，reason 选填 */
    @Data
    public static class ServiceStatusRequest {
        private String status;
        private String reason;
    }

    /** /admin/sensitive-word 新增 / 修改 */
    @Data
    public static class SensitiveWordRequest {
        private String word;
        private String category;
        private Boolean enabled;
    }
}
