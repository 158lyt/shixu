package com.shixu.admin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 拾序管理后台服务：/admin/** 全部接口（仅管理员可访问） */
@SpringBootApplication(scanBasePackages = "com.shixu")
@EnableFeignClients(basePackages = "com.shixu.admin.feign")
@EnableScheduling
public class AdminApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdminApplication.class, args);
    }
}
