package com.shixu.merchant.controller;

import com.shixu.common.BizException;
import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.annotation.PublicApi;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.merchant.dto.AdminAuditRequest;
import com.shixu.merchant.dto.MerchantApplyRequest;
import com.shixu.merchant.dto.MerchantVO;
import com.shixu.merchant.dto.ServiceItemRequest;
import com.shixu.merchant.dto.ServiceItemVO;
import com.shixu.merchant.service.MerchantService;
import com.shixu.merchant.service.ServiceItemService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 服务商接口（接口清单第七节） */
@RestController
@RequestMapping("/merchant")
public class MerchantController {

    private final MerchantService merchantService;
    private final ServiceItemService serviceItemService;

    public MerchantController(MerchantService merchantService, ServiceItemService serviceItemService) {
        this.merchantService = merchantService;
        this.serviceItemService = serviceItemService;
    }

    // ------------------------------------------------------------ 入驻

    @PostMapping("/apply")
    public Result<MerchantVO> apply(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                    @RequestBody MerchantApplyRequest req) {
        return Result.ok(merchantService.apply(req, cu));
    }

    @GetMapping("/me")
    public Result<MerchantVO> me(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(merchantService.me(cu));
    }

    @PublicApi
    @GetMapping("/list")
    public Result<PageResult<MerchantVO>> list(@RequestParam(required = false) String campus,
                                               @RequestParam(required = false) Integer page,
                                               @RequestParam(required = false) Integer size) {
        return Result.ok(merchantService.list(campus, page, size));
    }

    // ------------------------------------------------------------ 服务项目管理

    @GetMapping("/service")
    public Result<PageResult<ServiceItemVO>> myServices(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                        @RequestParam(required = false) Integer page,
                                                        @RequestParam(required = false) Integer size) {
        return Result.ok(serviceItemService.merchantServices(cu, page, size));
    }

    @PostMapping("/service")
    public Result<ServiceItemVO> createService(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                               @RequestBody ServiceItemRequest req) {
        return Result.ok(serviceItemService.create(req, cu));
    }

    @PutMapping("/service/{id}")
    public Result<ServiceItemVO> updateService(@PathVariable String id,
                                               @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                               @RequestBody ServiceItemRequest req) {
        return Result.ok(serviceItemService.update(id, req, cu));
    }

    @PutMapping("/service/{id}/status")
    public Result<ServiceItemVO> changeServiceStatus(@PathVariable String id,
                                                     @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                     @RequestBody AdminAuditRequest req) {
        String status = req == null ? null : req.getStatus();
        if (status == null || status.isBlank()) {
            throw BizException.badRequest("请指定目标状态");
        }
        return Result.ok(serviceItemService.setStatus(id, status.trim(), cu));
    }

    // ------------------------------------------------------------ 经营统计

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                             @RequestParam(required = false) String range) {
        return Result.ok(serviceItemService.stats(range, cu));
    }
}
