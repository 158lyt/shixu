package com.shixu.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {

    @NotBlank(message = "请输入手机号")
    @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确")
    private String phone;

    @NotBlank(message = "请输入密码")
    @Size(min = 6, max = 32, message = "密码长度需为 6–32 位")
    private String password;

    @NotBlank(message = "请输入昵称")
    @Size(min = 2, max = 20, message = "昵称长度需为 2–20 个字符")
    private String nickname;

    /** 选填；空串按缺省处理 */
    private String email;

    /** 选填；不传默认 HANGKONG */
    private String campus;
}
