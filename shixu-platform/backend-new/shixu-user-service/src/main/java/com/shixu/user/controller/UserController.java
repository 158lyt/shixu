package com.shixu.user.controller;

import com.shixu.common.ClientInfo;
import com.shixu.common.Result;
import com.shixu.common.annotation.PublicApi;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.user.dto.AuthResponse;
import com.shixu.user.dto.LoginRequest;
import com.shixu.user.dto.RealNameRequest;
import com.shixu.user.dto.RegisterRequest;
import com.shixu.user.dto.UpdateProfileRequest;
import com.shixu.user.dto.UserVO;
import com.shixu.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 用户与账号接口（接口清单第一节） */
@RestController
@RequestMapping("/user")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PublicApi
    @PostMapping("/register")
    public Result<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        return Result.ok(userService.register(req));
    }

    @PublicApi
    @PostMapping("/login")
    public Result<AuthResponse> login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return Result.ok(userService.login(req, ClientInfo.ip(http), ClientInfo.userAgent(http)));
    }

    @PostMapping("/logout")
    public Result<Void> logout(@RequestAttribute(value = AuthInterceptor.ATTR_TOKEN, required = false) String token) {
        userService.logout(token);
        return Result.ok();
    }

    @GetMapping("/me")
    public Result<UserVO> me(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(userService.me(cu));
    }

    @PutMapping("/me")
    public Result<UserVO> updateMe(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                   @Valid @RequestBody UpdateProfileRequest req) {
        return Result.ok(userService.updateProfile(cu, req));
    }

    @PutMapping("/real-name")
    public Result<UserVO> realName(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                   @Valid @RequestBody RealNameRequest req) {
        return Result.ok(userService.submitRealName(cu, req));
    }
}
