package com.shixu.goods.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.UserBrief;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/** 调用用户服务的内部接口：取卖家昵称与信用分 */
@FeignClient(name = "shixu-user-service", fallbackFactory = UserClientFallbackFactory.class)
public interface UserClient {

    @GetMapping("/internal/user/{id}")
    Result<UserBrief> get(@PathVariable("id") String id);

    @GetMapping("/internal/user/batch")
    Result<List<UserBrief>> batch(@RequestParam("ids") List<String> ids);
}
