package com.shixu.merchant.controller;

import com.shixu.common.PageResult;
import com.shixu.common.Result;
import com.shixu.common.annotation.PublicApi;
import com.shixu.merchant.dto.ServiceItemVO;
import com.shixu.merchant.service.ServiceItemService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 学生端：公开的校园服务列表 */
@RestController
@RequestMapping("/service")
public class ServiceController {

    private final ServiceItemService serviceItemService;

    public ServiceController(ServiceItemService serviceItemService) {
        this.serviceItemService = serviceItemService;
    }

    @PublicApi
    @GetMapping("/online")
    public Result<PageResult<ServiceItemVO>> online(@RequestParam(required = false) String category,
                                                    @RequestParam(required = false) String campus,
                                                    @RequestParam(required = false) Integer page,
                                                    @RequestParam(required = false) Integer size) {
        return Result.ok(serviceItemService.online(category, campus, page, size));
    }
}
