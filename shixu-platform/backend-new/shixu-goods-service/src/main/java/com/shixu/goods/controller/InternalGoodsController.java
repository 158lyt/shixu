package com.shixu.goods.controller;

import com.shixu.common.BizException;
import com.shixu.common.Result;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.goods.dto.StatusRequest;
import com.shixu.goods.service.GoodsService;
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
@RequestMapping("/internal/goods")
public class InternalGoodsController {

    private final GoodsService goodsService;

    public InternalGoodsController(GoodsService goodsService) {
        this.goodsService = goodsService;
    }

    @GetMapping("/batch")
    public Result<List<GoodsBrief>> batch(@RequestParam("ids") List<String> ids) {
        return Result.ok(goodsService.internalBatch(ids));
    }

    @GetMapping("/{id}")
    public Result<GoodsBrief> get(@PathVariable String id) {
        return Result.ok(goodsService.internalGet(id));
    }

    /** 预约联动改物品状态：ON_SALE→RESERVED；RESERVED→ON_SALE / COMPLETED */
    @PutMapping("/{id}/status")
    public Result<GoodsBrief> changeStatus(@PathVariable String id, @RequestBody StatusRequest req) {
        String status = req == null ? null : req.getStatus();
        if (status == null || status.isBlank()) {
            throw BizException.badRequest("请指定目标状态");
        }
        return Result.ok(goodsService.internalChangeStatus(id, status.trim()));
    }

    /** 推荐服务用：全部在售物品（按热度排序） */
    @GetMapping("/candidates")
    public Result<List<com.shixu.goods.dto.GoodsItemVO>> candidates(@RequestParam(value = "limit", required = false) Integer limit) {
        return Result.ok(goodsService.internalCandidates(limit));
    }

    /** 管理端“刷新缓存”：清理物品列表缓存与推荐缓存 */
    @PostMapping("/cache/evict")
    public Result<Void> evictCaches() {
        goodsService.evictCaches();
        return Result.ok();
    }
}
