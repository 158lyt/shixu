package com.shixu.user.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginRequest {

    /** 手机号或邮箱；兼容 phone、email 两种字段名 */
    private String account;
    private String phone;
    private String email;

    @NotBlank(message = "请输入密码")
    private String password;
}
