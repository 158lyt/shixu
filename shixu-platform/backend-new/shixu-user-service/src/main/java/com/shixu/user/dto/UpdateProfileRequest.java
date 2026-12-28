package com.shixu.user.dto;

import com.shixu.user.entity.Privacy;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 修改个人资料：字段都可选，只有传了的（非 null）才更新 */
@Data
public class UpdateProfileRequest {

    @Size(min = 2, max = 20, message = "昵称长度需为 2–20 个字符")
    private String nickname;

    @Size(max = 100, message = "个人简介不能超过 100 字")
    private String bio;

    @Size(max = 200, message = "头像路径不能超过 200 字")
    private String avatar;

    @Size(max = 50, message = "楼栋不能超过 50 字")
    private String building;

    @Size(max = 50, message = "联系方式不能超过 50 字")
    private String contact;

    /** 传空串表示清空邮箱 */
    @Size(max = 100, message = "邮箱不能超过 100 字")
    private String email;

    private String campus;

    private Privacy privacy;
}
