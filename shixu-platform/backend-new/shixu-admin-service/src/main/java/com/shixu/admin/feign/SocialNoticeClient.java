package com.shixu.admin.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.NoticeCreateRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "shixu-social-service", fallbackFactory = SocialNoticeClientFallbackFactory.class)
public interface SocialNoticeClient {

    /** 管理动作的站内通知由履约社交服务统一落库 notice */
    @PostMapping("/internal/notice")
    Result<Void> createNotice(@RequestBody NoticeCreateRequest req);
}
