package com.shixu.social.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.CreditChangeRequest;
import com.shixu.common.dto.UserBrief;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "shixu-user-service", fallbackFactory = UserClientFallbackFactory.class)
public interface UserClient {

    @GetMapping("/internal/user/{id}")
    Result<UserBrief> get(@PathVariable("id") String id);

    @GetMapping("/internal/user/batch")
    Result<List<UserBrief>> batch(@RequestParam("ids") List<String> ids);

    @PostMapping("/internal/user/{id}/credit")
    Result<UserBrief> addCredit(@PathVariable("id") String id, @RequestBody CreditChangeRequest req);
}
