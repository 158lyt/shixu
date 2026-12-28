package com.shixu.social;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 拾序履约社交服务：预约与履约、评价、聊天、站内消息、举报、公告 */
@SpringBootApplication(scanBasePackages = "com.shixu")
@EnableFeignClients(basePackages = "com.shixu.social.feign")
@EnableScheduling
public class SocialApplication {

    public static void main(String[] args) {
        SpringApplication.run(SocialApplication.class, args);
    }
}
