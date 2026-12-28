package com.shixu.social.controller;

import com.shixu.common.Result;
import com.shixu.common.dto.CancelByGoodsRequest;
import com.shixu.common.dto.NoticeCreateRequest;
import com.shixu.social.service.AppointService;
import com.shixu.social.service.NoticeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 仅供服务间 Feign 调用（网关不暴露 /internal/**） */
@RestController
@RequestMapping("/internal")
public class InternalSocialController {

    private final NoticeService noticeService;
    private final AppointService appointService;

    public InternalSocialController(NoticeService noticeService, AppointService appointService) {
        this.noticeService = noticeService;
        this.appointService = appointService;
    }

    @PostMapping("/notice")
    public Result<Void> createNotice(@RequestBody NoticeCreateRequest req) {
        noticeService.create(req);
        return Result.ok();
    }

    @GetMapping("/appoint/active")
    public Result<Boolean> hasActiveAppoint(@RequestParam("goodsId") String goodsId) {
        return Result.ok(appointService.hasActiveAppoint(goodsId));
    }

    @PostMapping("/appoint/cancel-by-goods")
    public Result<Void> cancelByGoods(@RequestBody CancelByGoodsRequest req) {
        appointService.cancelByGoods(req);
        return Result.ok();
    }
}
