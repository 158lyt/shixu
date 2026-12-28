package com.shixu.merchant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/** 拾序服务商服务：入驻申请、服务项目、经营统计 */
@SpringBootApplication(scanBasePackages = "com.shixu")
@EnableFeignClients(basePackages = "com.shixu.merchant.feign")
public class MerchantApplication {

    public static void main(String[] args) {
        SpringApplication.run(MerchantApplication.class, args);
    }
}
