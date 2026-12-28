package com.shixu.social.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.common.dto.StatusChangeRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "shixu-goods-service", fallbackFactory = GoodsClientFallbackFactory.class)
public interface GoodsClient {

    @GetMapping("/internal/goods/{id}")
    Result<GoodsBrief> get(@PathVariable("id") String id);

    @GetMapping("/internal/goods/batch")
    Result<List<GoodsBrief>> batch(@RequestParam("ids") List<String> ids);

    /** 预约联动改物品状态：ON_SALE→RESERVED；RESERVED→ON_SALE / COMPLETED */
    @PutMapping("/internal/goods/{id}/status")
    Result<GoodsBrief> changeStatus(@PathVariable("id") String id, @RequestBody StatusChangeRequest req);
}
