package com.shixu.recommend.controller;

import com.shixu.common.Result;
import com.shixu.common.annotation.PublicApi;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.recommend.service.RecommendService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 推荐接口（接口清单第二节 13–14）：公开，带 token 时按当前用户个性化推荐 */
@RestController
@RequestMapping("/recommend")
public class RecommendController {

    private final RecommendService recommendService;

    public RecommendController(RecommendService recommendService) {
        this.recommendService = recommendService;
    }

    @PublicApi
    @GetMapping("/home")
    public Result<Map<String, Object>> home(@RequestParam(required = false) Integer limit,
                                            @RequestAttribute(value = AuthInterceptor.ATTR_CURRENT_USER, required = false)
                                            CurrentUser cu) {
        return Result.ok(recommendService.home(cu, limit));
    }

    @PublicApi
    @GetMapping("/hot")
    public Result<Map<String, Object>> hot(@RequestParam(required = false) Integer limit) {
        return Result.ok(recommendService.hot(limit));
    }
}
