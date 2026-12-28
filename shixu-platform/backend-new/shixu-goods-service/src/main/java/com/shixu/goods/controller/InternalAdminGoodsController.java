package com.shixu.goods.controller;

import com.shixu.common.BizException;
import com.shixu.common.Result;
import com.shixu.common.dto.GoodsAuditItem;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.goods.dto.AuditRequest;
import com.shixu.goods.service.GoodsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 管理服务的内部接口：物品审核列表、审核通过/驳回、强制下架（操作日志由管理服务写 oper_log） */
@RestController
@RequestMapping("/internal/admin/goods")
public class InternalAdminGoodsController {

    private final GoodsService goodsService;

    public InternalAdminGoodsController(GoodsService goodsService) {
        this.goodsService = goodsService;
    }

    @GetMapping("/audit")
    public Result<List<GoodsAuditItem>> auditList(@RequestParam(value = "status", required = false) String status) {
        return Result.ok(goodsService.adminAuditList(status));
    }

    @PutMapping("/{id}/audit")
    public Result<GoodsBrief> audit(@PathVariable String id, @RequestBody AuditRequest req) {
        if (req == null || req.getStatus() == null || req.getStatus().isBlank()) {
            throw BizException.badRequest("请指定审核结果");
        }
        return Result.ok(goodsService.adminAudit(id, req.getStatus().trim(), req.getReason(), req.getAdminId()));
    }

    @PutMapping("/{id}/offline")
    public Result<GoodsBrief> offline(@PathVariable String id, @RequestBody AuditRequest req) {
        if (req == null || req.getReason() == null || req.getReason().isBlank()) {
            throw BizException.badRequest("请填写强制下架原因");
        }
        return Result.ok(goodsService.adminOffline(id, req.getReason(), req.getAdminId()));
    }
}
