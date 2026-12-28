package com.shixu.user.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 隐私设置：按字段控制是否公开楼栋、联系方式，默认 {showBuilding: true, showContact: false} */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Privacy {
    private Boolean showBuilding;
    private Boolean showContact;

    public static Privacy defaults() {
        return new Privacy(true, false);
    }
}
