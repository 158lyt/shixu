package com.shixu.goods.controller;

import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.annotation.PublicApi;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.goods.dto.GoodsItemVO;
import com.shixu.goods.dto.WantBuyCreateResponse;
import com.shixu.goods.dto.WantBuyRequest;
import com.shixu.goods.dto.WantBuyVO;
import com.shixu.goods.service.WantBuyService;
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

/** 求购与撮合接口（接口清单第三节） */
@RestController
@RequestMapping("/want-buy")
public class WantBuyController {

    private final WantBuyService wantBuyService;

    public WantBuyController(WantBuyService wantBuyService) {
        this.wantBuyService = wantBuyService;
    }

    @PublicApi
    @GetMapping
    public Result<PageResult<WantBuyVO>> list(@RequestParam(required = false) String keyword,
                                              @RequestParam(required = false) String status,
                                              @RequestParam(required = false) Integer page,
                                              @RequestParam(required = false) Integer size) {
        return Result.ok(wantBuyService.list(keyword, status, page, size));
    }

    @PostMapping
    public Result<WantBuyCreateResponse> create(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                @RequestBody WantBuyRequest req) {
        return Result.ok(wantBuyService.create(req, cu));
    }

    @PublicApi
    @GetMapping("/{id}/matches")
    public Result<List<GoodsItemVO>> matches(@PathVariable String id) {
        return Result.ok(wantBuyService.matches(id));
    }

    @PutMapping("/{id}")
    public Result<WantBuyVO> update(@PathVariable String id,
                                    @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                    @RequestBody WantBuyRequest req) {
        return Result.ok(wantBuyService.update(id, req, cu));
    }

    @PutMapping("/{id}/close")
    public Result<WantBuyVO> close(@PathVariable String id,
                                   @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(wantBuyService.close(id, cu));
    }

    @GetMapping("/mine")
    public Result<PageResult<WantBuyVO>> mine(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                              @RequestParam(required = false) Integer page,
                                              @RequestParam(required = false) Integer size) {
        return Result.ok(wantBuyService.mine(cu, page, size));
    }
}
