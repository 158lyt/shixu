package com.shixu.merchant.controller;

import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.ScoreUpdateRequest;
import com.shixu.common.dto.ServiceItemBrief;
import com.shixu.merchant.dto.AdminAuditRequest;
import com.shixu.merchant.dto.MerchantVO;
import com.shixu.merchant.dto.ServiceItemVO;
import com.shixu.merchant.service.MerchantService;
import com.shixu.merchant.service.ServiceItemService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 仅供服务间 Feign 调用（网关不暴露 /internal/**） */
@RestController
@RequestMapping("/internal")
public class InternalMerchantController {

    private final MerchantService merchantService;
    private final ServiceItemService serviceItemService;

    public InternalMerchantController(MerchantService merchantService, ServiceItemService serviceItemService) {
        this.merchantService = merchantService;
        this.serviceItemService = serviceItemService;
    }

    // ------------------------------------------------------------ 给履约社交 / 物品服务用

    @GetMapping("/merchant/{id}")
    public Result<MerchantBrief> merchant(@PathVariable String id) {
        return Result.ok(merchantService.brief(id));
    }

    @GetMapping("/merchant/by-user/{userId}")
    public Result<MerchantBrief> merchantByUser(@PathVariable String userId) {
        return Result.ok(merchantService.briefByUser(userId));
    }

    @PutMapping("/merchant/{id}/score")
    public Result<Void> updateScore(@PathVariable String id, @RequestBody ScoreUpdateRequest req) {
        merchantService.updateScore(id, req);
        return Result.ok();
    }

    @GetMapping("/service/batch")
    public Result<List<ServiceItemBrief>> serviceBatch(@RequestParam("ids") List<String> ids) {
        return Result.ok(serviceItemService.briefBatch(ids));
    }

    @GetMapping("/service/{id}")
    public Result<ServiceItemBrief> service(@PathVariable String id) {
        return Result.ok(serviceItemService.brief(id));
    }

    // ------------------------------------------------------------ 给管理服务用

    @GetMapping("/admin/merchant")
    public Result<PageResult<MerchantVO>> adminMerchantList(@RequestParam(required = false) String status,
                                                            @RequestParam(required = false) String keyword,
                                                            @RequestParam(required = false) Integer page,
                                                            @RequestParam(required = false) Integer size) {
        return Result.ok(merchantService.adminList(status, keyword, page, size));
    }

    @PutMapping("/admin/merchant/{id}/audit")
    public Result<MerchantBrief> adminAudit(@PathVariable String id, @RequestBody AdminAuditRequest req) {
        return Result.ok(merchantService.adminAudit(id, req));
    }

    @GetMapping("/admin/merchant/{merchantId}/services")
    public Result<List<ServiceItemVO>> adminMerchantServices(@PathVariable String merchantId) {
        return Result.ok(serviceItemService.adminMerchantServices(merchantId));
    }

    @GetMapping("/admin/service")
    public Result<List<ServiceItemVO>> adminAllServices() {
        return Result.ok(serviceItemService.adminAllServices());
    }

    @PutMapping("/admin/service/{id}/status")
    public Result<ServiceItemVO> adminServiceStatus(@PathVariable String id, @RequestBody AdminAuditRequest req) {
        return Result.ok(serviceItemService.adminSetStatus(id, req));
    }
}
