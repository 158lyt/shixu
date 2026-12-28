package com.shixu.admin.controller;

import com.shixu.admin.dto.AdminRequests;
import com.shixu.admin.dto.AnnouncementAdminVO;
import com.shixu.admin.dto.LoginLogVO;
import com.shixu.admin.dto.OperLogVO;
import com.shixu.admin.dto.SensitiveWordVO;
import com.shixu.admin.service.AdminMaintenanceService;
import com.shixu.admin.service.AdminNoticeService;
import com.shixu.admin.service.AdminStatsService;
import com.shixu.admin.service.OperLogService;
import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.auth.AuthInterceptor;
import com.shixu.common.auth.CurrentUser;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** 管理后台：公告、日志、统计、缓存刷新、备份、敏感词（接口清单第八节 16–26） */
@RestController
@RequestMapping("/admin")
public class AdminSystemController {

    private final AdminNoticeService adminNoticeService;
    private final OperLogService operLogService;
    private final AdminStatsService adminStatsService;
    private final AdminMaintenanceService adminMaintenanceService;

    public AdminSystemController(AdminNoticeService adminNoticeService, OperLogService operLogService,
                                 AdminStatsService adminStatsService, AdminMaintenanceService adminMaintenanceService) {
        this.adminNoticeService = adminNoticeService;
        this.operLogService = operLogService;
        this.adminStatsService = adminStatsService;
        this.adminMaintenanceService = adminMaintenanceService;
    }

    // ------------------------------------------------------------ 公告

    @GetMapping("/notice")
    public Result<PageResult<AnnouncementAdminVO>> notices(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                           @RequestParam(required = false) Integer page,
                                                           @RequestParam(required = false) Integer size) {
        cu.requireAdmin();
        return Result.ok(adminNoticeService.list(page, size));
    }

    @PostMapping("/notice")
    public Result<AnnouncementAdminVO> createNotice(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                    @RequestBody(required = false) AdminRequests.NoticeRequest req) {
        cu.requireAdmin();
        return Result.ok(adminNoticeService.create(req, cu));
    }

    @PutMapping("/notice/{id}/withdraw")
    public Result<AnnouncementAdminVO> withdrawNotice(@PathVariable String id,
                                                      @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        cu.requireAdmin();
        return Result.ok(adminNoticeService.withdraw(id, cu));
    }

    // ------------------------------------------------------------ 日志

    @GetMapping("/log")
    public Result<PageResult<OperLogVO>> logs(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                              @RequestParam(required = false) String action,
                                              @RequestParam(required = false) Integer page,
                                              @RequestParam(required = false) Integer size) {
        cu.requireAdmin();
        return Result.ok(operLogService.list(action, page, size));
    }

    @GetMapping("/login-log")
    public Result<PageResult<LoginLogVO>> loginLogs(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                                    @RequestParam(required = false) Boolean success,
                                                    @RequestParam(required = false) Integer page,
                                                    @RequestParam(required = false) Integer size) {
        cu.requireAdmin();
        return Result.ok(operLogService.loginLogs(success, page, size));
    }

    // ------------------------------------------------------------ 统计

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                             @RequestParam(required = false) String range) {
        cu.requireAdmin();
        return Result.ok(adminStatsService.stats(range));
    }

    @GetMapping("/stats/export")
    public ResponseEntity<byte[]> exportStats(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                              @RequestParam(required = false) String range) {
        cu.requireAdmin();
        byte[] data = adminStatsService.exportCsv(range);
        String r = (range == null || range.isBlank()) ? "month" : range.trim();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("shixu-stats-" + r + ".csv", StandardCharsets.UTF_8).build());
        return ResponseEntity.ok().headers(headers).body(data);
    }

    // ------------------------------------------------------------ 系统维护

    @PostMapping("/cache/refresh")
    public Result<Map<String, Object>> refreshCache(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        cu.requireAdmin();
        return Result.ok(adminMaintenanceService.refreshCache(cu));
    }

    @PostMapping("/backup")
    public Result<Map<String, Object>> backup(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        cu.requireAdmin();
        return Result.ok(adminMaintenanceService.manualBackup(cu));
    }

    @GetMapping("/backup")
    public Result<List<Map<String, Object>>> backups(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        cu.requireAdmin();
        return Result.ok(adminMaintenanceService.backups());
    }

    // ------------------------------------------------------------ 敏感词（P2）

    @GetMapping("/sensitive-word")
    public Result<List<SensitiveWordVO>> words(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        cu.requireAdmin();
        return Result.ok(adminNoticeService.wordList());
    }

    @PostMapping("/sensitive-word")
    public Result<SensitiveWordVO> createWord(@RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                              @RequestBody(required = false) AdminRequests.SensitiveWordRequest req) {
        cu.requireAdmin();
        return Result.ok(adminNoticeService.wordCreate(req, cu));
    }

    @PutMapping("/sensitive-word/{id}")
    public Result<SensitiveWordVO> updateWord(@PathVariable String id,
                                              @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu,
                                              @RequestBody(required = false) AdminRequests.SensitiveWordRequest req) {
        cu.requireAdmin();
        return Result.ok(adminNoticeService.wordUpdate(id, req, cu));
    }

    @DeleteMapping("/sensitive-word/{id}")
    public Result<Void> deleteWord(@PathVariable String id,
                                   @RequestAttribute(AuthInterceptor.ATTR_CURRENT_USER) CurrentUser cu) {
        cu.requireAdmin();
        adminNoticeService.wordDelete(id);
        return Result.ok();
    }
}
