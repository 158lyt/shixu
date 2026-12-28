package com.shixu.common.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 内部接口：修改用户角色（服务商审核通过时 STUDENT -> MERCHANT） */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoleChangeRequest {
    private String role;
}
