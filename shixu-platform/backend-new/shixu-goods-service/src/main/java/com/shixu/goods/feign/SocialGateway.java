package com.shixu.goods.feign;

import com.shixu.common.BizException;
import com.shixu.common.ErrorCode;
import com.shixu.common.Result;
import com.shixu.common.dto.CancelByGoodsRequest;
import com.shixu.common.dto.NoticeCreateRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** 与履约社交服务的交互封装：站内消息、有效预约检查、强制下架联动取消 */
@Slf4j
@Component
public class SocialGateway {

    private final SocialClient socialClient;

    public SocialGateway(SocialClient socialClient) {
        this.socialClient = socialClient;
    }

    /** 推送站内消息：尽力而为，失败只记日志，不影响主流程 */
    public void notice(NoticeCreateRequest req) {
        try {
            socialClient.createNotice(req);
        } catch (Exception e) {
            log.warn("推送站内消息失败 userId={}: {}", req.getUserId(), e.getMessage());
        }
    }

    /** 物品是否有进行中的预约：必须拿到准确结果，服务不可用时返回 503 让操作失败，避免数据不一致 */
    public boolean hasActiveAppoint(String goodsId) {
        try {
            Result<Boolean> r = socialClient.hasActiveAppoint(goodsId);
            if (r != null && r.getCode() == 0 && r.getData() != null) {
                return r.getData();
            }
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "预约服务暂时不可用，请稍后再试");
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("查询有效预约失败 goodsId={}: {}", goodsId, e.getMessage());
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "预约服务暂时不可用，请稍后再试");
        }
    }

    /** 管理员强制下架：联动取消预约（尽力而为） */
    public void cancelByGoods(String goodsId, String reason, String adminId) {
        try {
            CancelByGoodsRequest req = new CancelByGoodsRequest();
            req.setGoodsId(goodsId);
            req.setReason(reason);
            req.setAdminId(adminId);
            socialClient.cancelByGoods(req);
        } catch (Exception e) {
            log.warn("联动取消预约失败 goodsId={}: {}", goodsId, e.getMessage());
        }
    }
}
