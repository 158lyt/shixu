package com.shixu.admin.controller;

import com.shixu.admin.dto.AdminRequests;
import com.shixu.admin.dto.MerchantVO;
import com.shixu.admin.dto.ReportVO;
import com.shixu.admin.dto.ServiceItemVO;
import com.shixu.admin.service.AdminContentService;
import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.common.dto.GoodsAuditItem;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.common.dto.MerchantBrief;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 管理后台：内容审核（物品 / 服务项目）、服务商管理、举报处理（接口清单第八节 6–15） */
@RestController
@RequestMapping("/admin")
public class AdminContentController {

    private final AdminContentService adminContentService;

    public AdminContentController(AdminContentService adminContentService) {
        this.adminContentService = adminContentService;
    }

    // ------------------------------------------------------------ 服务商

    @GetMapping("/merchant")
    public Result<PageResult<MerchantVO>> merchants(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                    @RequestParam(required = false) String status,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) Integer page,
                                                    @RequestParam(required = false) Integer size) {
        cu.requireAdmin();
        return Result.ok(adminContentService.merchantList(status, keyword, page, size));
    }

    @PutMapping("/merchant/{id}/audit")
    public Result<MerchantBrief> merchantAudit(@PathVariable String id,
                                               @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                               @RequestBody(required = false) AdminRequests.MerchantAuditRequest req) {
        cu.requireAdmin();
        return Result.ok(adminContentService.merchantAudit(id, req, cu));
    }

    @GetMapping("/merchant/{merchantId}/services")
    public Result<List<ServiceItemVO>> merchantServices(@PathVariable String merchantId,
                                                        @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        cu.requireAdmin();
        return Result.ok(adminContentService.merchantServices(merchantId));
    }

    // ------------------------------------------------------------ 服务项目

    @GetMapping("/service")
    public Result<List<ServiceItemVO>> allServices(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        cu.requireAdmin();
        return Result.ok(adminContentService.allServices());
    }

    @PutMapping("/service/{id}/status")
    public Result<ServiceItemVO> serviceStatus(@PathVariable String id,
                                               @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                               @RequestBody(required = false) AdminRequests.ServiceStatusRequest req) {
        cu.requireAdmin();
        return Result.ok(adminContentService.serviceStatus(id, req, cu));
    }

    // ------------------------------------------------------------ 物品审核

    @GetMapping("/goods/audit")
    public Result<List<GoodsAuditItem>> goodsAuditList(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                       @RequestParam(required = false) String status) {
        cu.requireAdmin();
        return Result.ok(adminContentService.goodsAuditList(status));
    }

    @PutMapping("/goods/{id}/audit")
    public Result<GoodsBrief> goodsAudit(@PathVariable String id,
                                         @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                         @RequestBody(required = false) AdminRequests.GoodsAuditRequest req) {
        cu.requireAdmin();
        return Result.ok(adminContentService.goodsAudit(id, req, cu));
    }

    @PutMapping("/goods/{id}/offline")
    public Result<GoodsBrief> goodsOffline(@PathVariable String id,
                                           @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                           @RequestBody(required = false) AdminRequests.OfflineRequest req) {
        cu.requireAdmin();
        return Result.ok(adminContentService.goodsOffline(id, req, cu));
    }

    // ------------------------------------------------------------ 举报

    @GetMapping("/report")
    public Result<PageResult<ReportVO>> reports(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) String targetType,
                                                @RequestParam(required = false) Integer page,
                                                @RequestParam(required = false) Integer size) {
        cu.requireAdmin();
        return Result.ok(adminContentService.reportList(status, targetType, page, size));
    }

    @PutMapping("/report/{id}")
    public Result<ReportVO> handleReport(@PathVariable String id,
                                         @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                         @RequestBody(required = false) AdminRequests.ReportHandleRequest req) {
        cu.requireAdmin();
        return Result.ok(adminContentService.reportHandle(id, req, cu));
    }
}
