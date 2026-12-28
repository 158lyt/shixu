package com.shixu.social.controller;

import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.annotation.PublicApi;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import com.shixu.social.dto.AnnouncementVO;
import com.shixu.social.dto.NoticeVO;
import com.shixu.social.service.NoticeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/** 个人站内消息与平台公告接口（接口清单第六节 6–10） */
@RestController
@RequestMapping("/notice")
public class NoticeController {

    private final NoticeService noticeService;

    public NoticeController(NoticeService noticeService) {
        this.noticeService = noticeService;
    }

    @GetMapping("/my")
    public Result<PageResult<NoticeVO>> my(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                           @RequestParam(required = false) String type,
                                           @RequestParam(required = false) Integer page,
                                           @RequestParam(required = false) Integer size) {
        return Result.ok(noticeService.my(cu, type, page, size));
    }

    @GetMapping("/unread-count")
    public Result<Map<String, Object>> unreadCount(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        Map<String, Object> res = new HashMap<>();
        res.put("count", noticeService.unreadCount(cu));
        return Result.ok(res);
    }

    @PutMapping("/{id}/read")
    public Result<NoticeVO> markRead(@PathVariable String id,
                                     @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        return Result.ok(noticeService.markRead(id, cu));
    }

    @PutMapping("/read-all")
    public Result<Map<String, Object>> readAll(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        Map<String, Object> res = new HashMap<>();
        res.put("updated", noticeService.readAll(cu));
        return Result.ok(res);
    }

    @PublicApi
    @GetMapping("/announcements")
    public Result<PageResult<AnnouncementVO>> announcements(@RequestParam(required = false) Integer page,
                                                            @RequestParam(required = false) Integer size) {
        return Result.ok(noticeService.announcements(page, size));
    }
}
