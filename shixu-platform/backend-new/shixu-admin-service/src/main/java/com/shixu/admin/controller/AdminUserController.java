package com.shixu.admin.controller;

import com.shixu.admin.dto.AdminRequests;
import com.shixu.admin.dto.AdminUserVO;
import com.shixu.admin.service.AdminUserService;
import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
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

/** 管理后台：待办与用户管理（接口清单第八节 1–5） */
@RestController
@RequestMapping("/admin")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping("/todo")
    public Result<Map<String, Object>> todo(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        cu.requireAdmin();
        return Result.ok(adminUserService.todo());
    }

    @GetMapping("/user")
    public Result<PageResult<AdminUserVO>> users(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                 @RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) String role,
                                                 @RequestParam(required = false) String realNameStatus,
                                                 @RequestParam(required = false) String status,
                                                 @RequestParam(required = false) Integer page,
                                                 @RequestParam(required = false) Integer size) {
        cu.requireAdmin();
        return Result.ok(adminUserService.list(keyword, role, realNameStatus, status, page, size));
    }

    @PutMapping("/user/{id}/verify")
    public Result<AdminUserVO> verify(@PathVariable String id,
                                      @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                      @RequestBody(required = false) AdminRequests.VerifyRequest req) {
        cu.requireAdmin();
        return Result.ok(adminUserService.verify(id, req, cu));
    }

    @PostMapping("/user/{id}/warn")
    public Result<AdminUserVO> warn(@PathVariable String id,
                                    @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                    @RequestBody(required = false) AdminRequests.WarnRequest req) {
        cu.requireAdmin();
        return Result.ok(adminUserService.warn(id, req, cu));
    }

    @PutMapping("/user/{id}/status")
    public Result<AdminUserVO> changeStatus(@PathVariable String id,
                                            @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                            @RequestBody(required = false) AdminRequests.AccountStatusRequest req) {
        cu.requireAdmin();
        return Result.ok(adminUserService.changeStatus(id, req, cu));
    }
}
