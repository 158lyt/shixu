package com.shixu.admin.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.GoodsAuditItem;
import com.shixu.common.dto.GoodsBrief;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@FeignClient(name = "shixu-goods-service", fallbackFactory = GoodsAdminClientFallbackFactory.class)
public interface GoodsAdminClient {

    @GetMapping("/internal/admin/goods/audit")
    Result<List<GoodsAuditItem>> auditList(@RequestParam(value = "status", required = false) String status);

    @PutMapping("/internal/admin/goods/{id}/audit")
    Result<GoodsBrief> audit(@PathVariable("id") String id, @RequestBody Map<String, Object> body);

    @PutMapping("/internal/admin/goods/{id}/offline")
    Result<GoodsBrief> offline(@PathVariable("id") String id, @RequestBody Map<String, Object> body);

    @PostMapping("/internal/goods/cache/evict")
    Result<Void> evictGoodsCache();
}
