package com.shixu.social.controller;

import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.annotation.PublicApi;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.social.dto.EvaluateRequest;
import com.shixu.social.dto.EvaluateVO;
import com.shixu.social.dto.ReplyRequest;
import com.shixu.social.service.EvaluateService;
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

/** 评价接口（接口清单第五节） */
@RestController
@RequestMapping("/evaluate")
public class EvaluateController {

    private final EvaluateService evaluateService;

    public EvaluateController(EvaluateService evaluateService) {
        this.evaluateService = evaluateService;
    }

    @PostMapping
    public Result<EvaluateVO> create(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                     @RequestBody EvaluateRequest req) {
        return Result.ok(evaluateService.create(req, cu));
    }

    @GetMapping("/check/{appointId}")
    public Result<Map<String, Object>> check(@PathVariable String appointId,
                                             @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(evaluateService.check(appointId, cu));
    }

    @PublicApi
    @GetMapping("/user/{userId}")
    public Result<PageResult<EvaluateVO>> byUser(@PathVariable String userId,
                                                 @RequestParam(required = false) Integer page,
                                                 @RequestParam(required = false) Integer size) {
        return Result.ok(evaluateService.byUser(userId, page, size));
    }

    @PublicApi
    @GetMapping("/goods/{goodsId}")
    public Result<PageResult<EvaluateVO>> byGoods(@PathVariable String goodsId,
                                                  @RequestParam(required = false) Integer page,
                                                  @RequestParam(required = false) Integer size) {
        return Result.ok(evaluateService.byGoods(goodsId, page, size));
    }

    @GetMapping("/my/received")
    public Result<PageResult<EvaluateVO>> myReceived(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                     @RequestParam(required = false) Integer page,
                                                     @RequestParam(required = false) Integer size) {
        return Result.ok(evaluateService.myReceived(cu, page, size));
    }

    @PutMapping("/{id}/reply")
    public Result<EvaluateVO> reply(@PathVariable String id,
                                    @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                    @RequestBody(required = false) ReplyRequest req) {
        return Result.ok(evaluateService.reply(id, req == null ? null : req.getReply(), cu));
    }

    @GetMapping("/merchant")
    public Result<PageResult<EvaluateVO>> merchant(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                   @RequestParam(required = false) Integer page,
                                                   @RequestParam(required = false) Integer size) {
        return Result.ok(evaluateService.merchantReceived(cu, page, size));
    }
}
