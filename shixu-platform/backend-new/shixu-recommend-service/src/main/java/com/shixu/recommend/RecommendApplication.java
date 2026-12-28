package com.shixu.recommend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/** 拾序推荐匹配服务：行为采集、协同过滤推荐、热门降级、推荐缓存 */
@SpringBootApplication(scanBasePackages = "com.shixu")
@EnableFeignClients(basePackages = "com.shixu.recommend.feign")
public class RecommendApplication {

    public static void main(String[] args) {
        SpringApplication.run(RecommendApplication.class, args);
    }
}
