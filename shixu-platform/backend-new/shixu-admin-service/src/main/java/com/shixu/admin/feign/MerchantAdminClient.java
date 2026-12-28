package com.shixu.admin.feign;

import com.shixu.admin.dto.MerchantVO;
import com.shixu.admin.dto.ServiceItemVO;
import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.ServiceItemBrief;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@FeignClient(name = "shixu-merchant-service", fallbackFactory = MerchantAdminClientFallbackFactory.class)
public interface MerchantAdminClient {

    @GetMapping("/internal/admin/merchant")
    Result<PageResult<MerchantVO>> list(@RequestParam(value = "status", required = false) String status,
                                        @RequestParam(value = "keyword", required = false) String keyword,
                                        @RequestParam(value = "page", required = false) Integer page,
                                        @RequestParam(value = "size", required = false) Integer size);

    @PutMapping("/internal/admin/merchant/{id}/audit")
    Result<MerchantBrief> audit(@PathVariable("id") String id, @RequestBody Map<String, Object> body);

    @GetMapping("/internal/admin/merchant/{merchantId}/services")
    Result<List<ServiceItemVO>> merchantServices(@PathVariable("merchantId") String merchantId);

    @GetMapping("/internal/admin/service")
    Result<List<ServiceItemVO>> allServices();

    @PutMapping("/internal/admin/service/{id}/status")
    Result<ServiceItemVO> serviceStatus(@PathVariable("id") String id, @RequestBody Map<String, Object> body);

    @GetMapping("/internal/merchant/{id}")
    Result<MerchantBrief> merchant(@PathVariable("id") String id);

    @GetMapping("/internal/service/{id}")
    Result<ServiceItemBrief> service(@PathVariable("id") String id);
}
