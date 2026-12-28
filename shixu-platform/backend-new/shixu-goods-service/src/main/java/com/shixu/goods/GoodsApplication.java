package com.shixu.goods;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/** 拾序闲置物品服务：物品、收藏、求购与撮合、敏感词初筛 */
@SpringBootApplication(scanBasePackages = "com.shixu")
@EnableFeignClients(basePackages = "com.shixu.goods.feign")
public class GoodsApplication {

    public static void main(String[] args) {
        SpringApplication.run(GoodsApplication.class, args);
    }
}
