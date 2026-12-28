package com.shixu.user.dto;

import lombok.Data;

/** 内部接口：修改用户角色（服务商审核通过时 STUDENT -> MERCHANT） */
@Data
public class RoleRequest {
    private String role;
}
