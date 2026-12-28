package com.shixu.common.dto;

import lombok.Data;

/** 跨服务传递的用户简要信息（Feign 内部接口返回） */
@Data
public class UserBrief {
    private String id;
    private String nickname;
    private String avatar;
    private Integer creditScore;
    private String campus;
    private String school;
    private String role;
    private String realNameStatus;
    private String status;
}
