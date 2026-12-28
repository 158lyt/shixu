package com.shixu.user.controller;

import com.shixu.common.Result;
import com.shixu.common.dto.UserBrief;
import com.shixu.user.dto.CreditRequest;
import com.shixu.user.dto.RoleRequest;
import com.shixu.user.service.UserService;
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
@RequestMapping("/internal/user")
public class InternalUserController {

    private final UserService userService;

    public InternalUserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/batch")
    public Result<List<UserBrief>> batch(@RequestParam("ids") List<String> ids) {
        return Result.ok(userService.batch(ids));
    }

    @GetMapping("/{id}")
    public Result<UserBrief> get(@PathVariable String id) {
        return Result.ok(userService.getBrief(id));
    }

    /** 评价写入后调整被评价人信用分 */
    @PostMapping("/{id}/credit")
    public Result<UserBrief> addCredit(@PathVariable String id, @RequestBody CreditRequest req) {
        return Result.ok(userService.addCredit(id, req.getDelta() == null ? 0 : req.getDelta()));
    }

    /** 服务商审核通过时把角色改为 MERCHANT */
    @PutMapping("/{id}/role")
    public Result<Void> changeRole(@PathVariable String id, @RequestBody RoleRequest req) {
        userService.changeRole(id, req.getRole());
        return Result.ok();
    }
}
