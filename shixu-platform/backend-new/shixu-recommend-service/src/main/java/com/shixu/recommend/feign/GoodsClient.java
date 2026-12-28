package com.shixu.recommend.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.GoodsBrief;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@FeignClient(name = "shixu-goods-service", fallbackFactory = GoodsClientFallbackFactory.class)
public interface GoodsClient {

    /** 全部在售物品（按热度排序，已是 GoodsItemVO 结构，推荐服务按原样透传给前端） */
    @GetMapping("/internal/goods/candidates")
    Result<List<Map<String, Object>>> candidates(@RequestParam("limit") Integer limit);

    @GetMapping("/internal/goods/batch")
    Result<List<GoodsBrief>> batch(@RequestParam("ids") List<String> ids);
}
