package com.shixu.merchant.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.RoleChangeRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "shixu-user-service", fallbackFactory = UserClientFallbackFactory.class)
public interface UserClient {

    /** 入驻审核通过：把账号角色改为 MERCHANT */
    @PutMapping("/internal/user/{id}/role")
    Result<Void> changeRole(@PathVariable("id") String id, @RequestBody RoleChangeRequest req);
}
