package com.shixu.social.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 预约过期失效定时任务：每分钟扫描一次，PENDING 过约定时间失效、CONFIRMED 过约定时间 24 小时未履约失效并释放物品 */
@Slf4j
@Component
public class AppointExpiryJob {

    private final AppointService appointService;

    public AppointExpiryJob(AppointService appointService) {
        this.appointService = appointService;
    }

    @Scheduled(initialDelay = 15000, fixedDelay = 60000)
    public void run() {
        try {
            appointService.expireOverdue();
        } catch (Exception e) {
            log.warn("预约过期处理失败: {}", e.getMessage());
        }
    }
}
