package com.shixu.goods.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.CancelByGoodsRequest;
import com.shixu.common.dto.NoticeCreateRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/** 调用履约社交服务的内部接口：站内消息、有效预约检查、强制下架联动取消预约 */
@FeignClient(name = "shixu-social-service", fallbackFactory = SocialClientFallbackFactory.class)
public interface SocialClient {

    @PostMapping("/internal/notice")
    Result<Void> createNotice(@RequestBody NoticeCreateRequest req);

    /** 物品是否有进行中的预约（PENDING 或 CONFIRMED） */
    @GetMapping("/internal/appoint/active")
    Result<Boolean> hasActiveAppoint(@RequestParam("goodsId") String goodsId);

    /** 管理员强制下架物品：联动取消该物品的进行中预约并通知双方 */
    @PostMapping("/internal/appoint/cancel-by-goods")
    Result<Void> cancelByGoods(@RequestBody CancelByGoodsRequest req);
}
