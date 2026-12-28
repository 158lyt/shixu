package com.shixu.social.controller;

import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.social.dto.ReportRequest;
import com.shixu.social.dto.ReportVO;
import com.shixu.social.service.ReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/** 举报接口（接口清单第六节 11–12） */
@RestController
@RequestMapping("/report")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping
    public Result<Map<String, Object>> create(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                              @RequestBody ReportRequest req) {
        Map<String, Object> res = new HashMap<>();
        res.put("id", reportService.create(req, cu));
        return Result.ok(res);
    }

    @GetMapping("/mine")
    public Result<PageResult<ReportVO>> mine(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                             @RequestParam(required = false) Integer page,
                                             @RequestParam(required = false) Integer size) {
        return Result.ok(reportService.mine(cu, page, size));
    }
}
