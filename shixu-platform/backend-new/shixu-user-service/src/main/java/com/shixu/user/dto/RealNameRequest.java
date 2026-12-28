package com.shixu.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 实名认证提交（不传照片）：学号、姓名、院系、楼栋、校区必填，联系方式选填 */
@Data
public class RealNameRequest {

    @NotBlank(message = "请填写学号")
    @Size(max = 20, message = "学号不能超过 20 字")
    @Pattern(regexp = "^\\S.*$", message = "学号格式不正确")
    private String studentNo;

    @NotBlank(message = "请填写真实姓名")
    @Size(max = 20, message = "真实姓名不能超过 20 字")
    private String realName;

    @NotBlank(message = "请填写院系")
    @Size(max = 50, message = "院系不能超过 50 字")
    private String college;

    @NotBlank(message = "请填写楼栋")
    @Size(max = 50, message = "楼栋不能超过 50 字")
    private String building;

    @NotBlank(message = "请选择校区")
    private String campus;

    @Size(max = 50, message = "联系方式不能超过 50 字")
    private String contact;
}
