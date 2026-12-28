package com.shixu.goods.controller;

import com.shixu.common.BizException;
import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.annotation.PublicApi;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.goods.dto.GoodsDetailVO;
import com.shixu.goods.dto.GoodsItemVO;
import com.shixu.goods.dto.GoodsRequest;
import com.shixu.goods.dto.StatusRequest;
import com.shixu.goods.service.CollectService;
import com.shixu.goods.service.GoodsService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 闲置物品与收藏接口（接口清单第二节） */
@RestController
@RequestMapping("/goods")
public class GoodsController {

    private final GoodsService goodsService;
    private final CollectService collectService;

    public GoodsController(GoodsService goodsService, CollectService collectService) {
        this.goodsService = goodsService;
        this.collectService = collectService;
    }

    // ------------------------------------------------------------ 公开接口

    @PublicApi
    @GetMapping
    public Result<PageResult<GoodsItemVO>> list(@RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String category,
                                                @RequestParam(required = false) String campus,
                                                @RequestParam(required = false) String building,
                                                @RequestParam(required = false) String tradeMode,
                                                @RequestParam(required = false) String minPrice,
                                                @RequestParam(required = false) String maxPrice,
                                                @RequestParam(required = false) String sort,
                                                @RequestParam(required = false) Integer page,
                                                @RequestParam(required = false) Integer size) {
        return Result.ok(goodsService.list(keyword, category, campus, building, tradeMode,
                GoodsService.parsePrice(minPrice, "最低价"), GoodsService.parsePrice(maxPrice, "最高价"),
                sort, page, size));
    }

    @PublicApi
    @GetMapping("/{id}")
    public Result<GoodsDetailVO> detail(@PathVariable String id,
                                        @RequestAttribute(value = AuthInterceptor.ATTR_CURRENT_USER, required = false)
                                        CurrentUser cu) {
        return Result.ok(goodsService.detail(id, cu));
    }

    @PublicApi
    @GetMapping("/{id}/similar")
    public Result<List<GoodsItemVO>> similar(@PathVariable String id,
                                             @RequestParam(required = false) Integer limit,
                                             @RequestAttribute(value = AuthInterceptor.ATTR_CURRENT_USER, required = false)
                                             CurrentUser cu) {
        return Result.ok(goodsService.similar(id, limit, cu));
    }

    // ------------------------------------------------------------ 发布 / 编辑 / 上下架

    @PostMapping
    public Result<GoodsDetailVO> create(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                        @RequestBody GoodsRequest req) {
        return Result.ok(goodsService.create(req, cu));
    }

    @PutMapping("/{id}")
    public Result<GoodsDetailVO> update(@PathVariable String id,
                                        @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                        @RequestBody GoodsRequest req) {
        return Result.ok(goodsService.update(id, req, cu));
    }

    @PutMapping("/{id}/status")
    public Result<GoodsDetailVO> changeStatus(@PathVariable String id,
                                              @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                              @RequestBody StatusRequest req) {
        String status = req == null ? null : req.getStatus();
        if (status == null || status.isBlank()) {
            throw BizException.badRequest("请指定目标状态");
        }
        return Result.ok(goodsService.changeStatus(id, status.trim(), cu));
    }

    @GetMapping("/mine")
    public Result<PageResult<GoodsItemVO>> mine(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(required = false) Integer page,
                                                @RequestParam(required = false) Integer size) {
        return Result.ok(goodsService.mine(cu, status, page, size));
    }

    @GetMapping("/{id}/can-offline")
    public Result<Map<String, Object>> canOffline(@PathVariable String id,
                                                  @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(goodsService.canOffline(id, cu));
    }

    // ------------------------------------------------------------ 收藏

    @PostMapping("/{id}/collect")
    public Result<Map<String, Object>> collect(@PathVariable String id,
                                               @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(collectService.collect(id, cu));
    }

    @DeleteMapping("/{id}/collect")
    public Result<Map<String, Object>> uncollect(@PathVariable String id,
                                                 @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(collectService.uncollect(id, cu));
    }

    @GetMapping("/collect/my")
    public Result<PageResult<GoodsItemVO>> myCollects(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                      @RequestParam(required = false) Integer page,
                                                      @RequestParam(required = false) Integer size) {
        return Result.ok(collectService.myCollects(cu, page, size));
    }

    @GetMapping("/{id}/collected")
    public Result<Map<String, Object>> collected(@PathVariable String id,
                                                 @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(collectService.collected(id, cu));
    }
}
