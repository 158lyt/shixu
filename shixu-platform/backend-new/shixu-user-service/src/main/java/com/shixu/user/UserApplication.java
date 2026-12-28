package com.shixu.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** 拾序用户服务：账号、会话、个人资料、实名认证、图片上传 */
@SpringBootApplication(scanBasePackages = "com.shixu")
public class UserApplication {

    public static void main(String[] args) {
        SpringApplication.run(UserApplication.class, args);
    }
}
