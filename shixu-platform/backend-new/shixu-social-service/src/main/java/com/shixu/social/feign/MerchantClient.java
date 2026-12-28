package com.shixu.social.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.ScoreUpdateRequest;
import com.shixu.common.dto.ServiceItemBrief;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "shixu-merchant-service", fallbackFactory = MerchantClientFallbackFactory.class)
public interface MerchantClient {

    @GetMapping("/internal/merchant/{id}")
    Result<MerchantBrief> merchant(@PathVariable("id") String id);

    @GetMapping("/internal/merchant/by-user/{userId}")
    Result<MerchantBrief> merchantByUser(@PathVariable("userId") String userId);

    @PutMapping("/internal/merchant/{id}/score")
    Result<Void> updateScore(@PathVariable("id") String id, @RequestBody ScoreUpdateRequest req);

    @GetMapping("/internal/service/{id}")
    Result<ServiceItemBrief> service(@PathVariable("id") String id);

    @GetMapping("/internal/service/batch")
    Result<List<ServiceItemBrief>> serviceBatch(@RequestParam("ids") List<String> ids);
}
