package com.shixu.social.controller;

import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.social.dto.AppointActionRequest;
import com.shixu.social.dto.AppointCreateRequest;
import com.shixu.social.dto.AppointVO;
import com.shixu.social.dto.ServiceAppointRequest;
import com.shixu.social.service.AppointService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 预约与履约接口（接口清单第四节）：物品预约与服务预约共用一套接口，靠 tradeMode 区分 */
@RestController
@RequestMapping("/appoint")
public class AppointController {

    private final AppointService appointService;

    public AppointController(AppointService appointService) {
        this.appointService = appointService;
    }

    @PostMapping
    public Result<AppointVO> create(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                    @RequestBody AppointCreateRequest req) {
        return Result.ok(appointService.create(req, cu));
    }

    @PostMapping("/service")
    public Result<AppointVO> createService(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                           @RequestBody ServiceAppointRequest req) {
        return Result.ok(appointService.createService(req, cu));
    }

    @GetMapping("/my")
    public Result<PageResult<AppointVO>> my(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                            @RequestParam(required = false) String side,
                                            @RequestParam(required = false) String kind,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) Integer page,
                                            @RequestParam(required = false) Integer size) {
        return Result.ok(appointService.my(cu, side, kind, status, page, size));
    }

    @GetMapping("/{id}")
    public Result<AppointVO> detail(@PathVariable String id,
                                    @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(appointService.detail(id, cu));
    }

    @PutMapping("/{id}/confirm")
    public Result<AppointVO> confirm(@PathVariable String id,
                                     @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(appointService.confirm(id, cu));
    }

    @PutMapping("/{id}/reject")
    public Result<AppointVO> reject(@PathVariable String id,
                                    @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                    @RequestBody(required = false) AppointActionRequest req) {
        return Result.ok(appointService.reject(id, req, cu));
    }

    @PutMapping("/{id}/cancel")
    public Result<AppointVO> cancel(@PathVariable String id,
                                    @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                    @RequestBody(required = false) AppointActionRequest req) {
        return Result.ok(appointService.cancel(id, req, cu));
    }

    @PutMapping("/{id}/reschedule")
    public Result<AppointVO> reschedule(@PathVariable String id,
                                        @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                        @RequestBody(required = false) AppointActionRequest req) {
        return Result.ok(appointService.reschedule(id, req, cu));
    }

    @PutMapping("/{id}/reschedule/respond")
    public Result<AppointVO> respondReschedule(@PathVariable String id,
                                               @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                               @RequestBody(required = false) AppointActionRequest req) {
        return Result.ok(appointService.respondReschedule(id, req, cu));
    }

    @PutMapping("/{id}/complete")
    public Result<AppointVO> complete(@PathVariable String id,
                                      @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                      @RequestBody(required = false) AppointActionRequest req) {
        return Result.ok(appointService.complete(id, req, cu));
    }

    @GetMapping("/{id}/fulfillment")
    public Result<AppointVO.FulfillmentVO> fulfillment(@PathVariable String id,
                                                       @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(appointService.fulfillment(id, cu));
    }
}
