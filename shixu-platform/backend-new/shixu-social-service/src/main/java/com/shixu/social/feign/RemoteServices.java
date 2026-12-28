package com.shixu.social.feign;

import com.shixu.common.BizException;
import com.shixu.common.ErrorCode;
import com.shixu.common.Result;
import com.shixu.common.dto.BehaviorEvent;
import com.shixu.common.dto.CreditChangeRequest;
import com.shixu.common.dto.GoodsBrief;
import com.shixu.common.dto.MerchantBrief;
import com.shixu.common.dto.ScoreUpdateRequest;
import com.shixu.common.dto.ServiceItemBrief;
import com.shixu.common.dto.StatusChangeRequest;
import com.shixu.common.dto.UserBrief;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 远程服务调用封装：
 *  - 用户 / 物品 / 服务商服务不可用时，关键操作用 503 中断，避免数据不一致
 *  - 通知、行为上报、信用分与店铺评分回写属于尽力而为，失败只记日志
 */
@Slf4j
@Component
public class RemoteServices {

    private final UserClient userClient;
    private final GoodsClient goodsClient;
    private final MerchantClient merchantClient;
    private final RecommendClient recommendClient;

    public RemoteServices(UserClient userClient, GoodsClient goodsClient, MerchantClient merchantClient,
                          RecommendClient recommendClient) {
        this.userClient = userClient;
        this.goodsClient = goodsClient;
        this.merchantClient = merchantClient;
        this.recommendClient = recommendClient;
    }

    // ------------------------------------------------------------ 用户

    public UserBrief user(String id) {
        try {
            Result<UserBrief> r = userClient.get(id);
            return (r != null && r.getCode() == 0) ? r.getData() : null;
        } catch (Exception e) {
            log.warn("获取用户信息失败 id={}: {}", id, e.getMessage());
            return null;
        }
    }

    public Map<String, UserBrief> users(Collection<String> ids) {
        Map<String, UserBrief> map = new HashMap<>();
        if (ids == null) {
            return map;
        }
        Set<String> set = new LinkedHashSet<>();
        for (String id : ids) {
            if (id != null && !id.isBlank()) {
                set.add(id);
            }
        }
        if (set.isEmpty()) {
            return map;
        }
        try {
            Result<List<UserBrief>> r = userClient.batch(new ArrayList<>(set));
            if (r != null && r.getCode() == 0 && r.getData() != null) {
                for (UserBrief b : r.getData()) {
                    map.put(b.getId(), b);
                }
            }
        } catch (Exception e) {
            log.warn("批量获取用户信息失败: {}", e.getMessage());
        }
        return map;
    }

    /** 调整信用分：尽力而为 */
    public void adjustCredit(String userId, int delta) {
        if (delta == 0) {
            return;
        }
        try {
            userClient.addCredit(userId, new CreditChangeRequest(delta));
        } catch (Exception e) {
            log.warn("调整信用分失败 userId={} delta={}: {}", userId, delta, e.getMessage());
        }
    }

    // ------------------------------------------------------------ 物品

    public GoodsBrief goods(String id) {
        Result<GoodsBrief> r;
        try {
            r = goodsClient.get(id);
        } catch (FeignException e) {
            if (e.status() == 404) {
                return null; // 物品不存在（业务 404），不是服务故障
            }
            log.warn("获取物品信息失败 id={}: {}", id, e.getMessage());
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
        } catch (Exception e) {
            log.warn("获取物品信息失败 id={}: {}", id, e.getMessage());
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
        }
        if (r == null) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
        }
        if (r.getCode() != 0) {
            // 熔断降级返回 fail(50300, ...) 时按服务不可用抛出
            throw new BizException(r.getCode() <= 0 ? ErrorCode.SERVICE_UNAVAILABLE : r.getCode(),
                    r.getMessage() == null ? "物品服务暂时不可用，请稍后再试" : r.getMessage());
        }
        return r.getData();
    }

    public Map<String, GoodsBrief> goodsBatch(Collection<String> ids) {
        Map<String, GoodsBrief> map = new HashMap<>();
        if (ids == null) {
            return map;
        }
        Set<String> set = new LinkedHashSet<>();
        for (String id : ids) {
            if (id != null && !id.isBlank()) {
                set.add(id);
            }
        }
        if (set.isEmpty()) {
            return map;
        }
        try {
            Result<List<GoodsBrief>> r = goodsClient.batch(new ArrayList<>(set));
            if (r != null && r.getCode() == 0 && r.getData() != null) {
                for (GoodsBrief b : r.getData()) {
                    map.put(b.getId(), b);
                }
            }
        } catch (Exception e) {
            log.warn("批量获取物品信息失败: {}", e.getMessage());
        }
        return map;
    }

    /** 预约联动改物品状态：失败抛 bizException（物品状态冲突为 409） */
    public GoodsBrief changeGoodsStatus(String goodsId, String target) {
        try {
            Result<GoodsBrief> r = goodsClient.changeStatus(goodsId, new StatusChangeRequest(target));
            if (r != null && r.getCode() == 0) {
                return r.getData();
            }
            if (r == null) {
                throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
            }
            throw new BizException(r.getCode() <= 0 ? ErrorCode.SERVICE_UNAVAILABLE : r.getCode(),
                    r.getMessage() == null ? "物品状态更新失败" : r.getMessage());
        } catch (BizException e) {
            throw e;
        } catch (FeignException e) {
            if (e.status() == 409) {
                throw BizException.conflict("物品状态冲突，请刷新后重试");
            }
            if (e.status() == 404) {
                throw BizException.notFound("物品不存在");
            }
            log.warn("变更物品状态失败 goodsId={} target={}: {}", goodsId, target, e.getMessage());
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
        } catch (Exception e) {
            log.warn("变更物品状态失败 goodsId={} target={}: {}", goodsId, target, e.getMessage());
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "物品服务暂时不可用，请稍后再试");
        }
    }

    /** 尽力而为的释放物品（取消 / 失效时把 RESERVED 放回 ON_SALE） */
    public void releaseGoodsQuietly(String goodsId, String target) {
        try {
            goodsClient.changeStatus(goodsId, new StatusChangeRequest(target));
        } catch (Exception e) {
            log.warn("释放物品状态失败 goodsId={} target={}: {}", goodsId, target, e.getMessage());
        }
    }

    // ------------------------------------------------------------ 服务商与服务项目

    public MerchantBrief merchant(String merchantId) {
        try {
            Result<MerchantBrief> r = merchantClient.merchant(merchantId);
            return (r != null && r.getCode() == 0) ? r.getData() : null;
        } catch (Exception e) {
            log.warn("获取服务商信息失败 id={}: {}", merchantId, e.getMessage());
            return null;
        }
    }

    public MerchantBrief merchantByUser(String userId) {
        try {
            Result<MerchantBrief> r = merchantClient.merchantByUser(userId);
            return (r != null && r.getCode() == 0) ? r.getData() : null;
        } catch (Exception e) {
            log.warn("按用户获取服务商信息失败 userId={}: {}", userId, e.getMessage());
            return null;
        }
    }

    public ServiceItemBrief service(String serviceId) {
        try {
            Result<ServiceItemBrief> r = merchantClient.service(serviceId);
            if (r != null && r.getCode() == 0) {
                return r.getData();
            }
            return null;
        } catch (Exception e) {
            log.warn("获取服务项目失败 id={}: {}", serviceId, e.getMessage());
            return null;
        }
    }

    public Map<String, ServiceItemBrief> services(Collection<String> ids) {
        Map<String, ServiceItemBrief> map = new HashMap<>();
        if (ids == null) {
            return map;
        }
        Set<String> set = new LinkedHashSet<>();
        for (String id : ids) {
            if (id != null && !id.isBlank()) {
                set.add(id);
            }
        }
        if (set.isEmpty()) {
            return map;
        }
        try {
            Result<List<ServiceItemBrief>> r = merchantClient.serviceBatch(new ArrayList<>(set));
            if (r != null && r.getCode() == 0 && r.getData() != null) {
                for (ServiceItemBrief b : r.getData()) {
                    map.put(b.getId(), b);
                }
            }
        } catch (Exception e) {
            log.warn("批量获取服务项目失败: {}", e.getMessage());
        }
        return map;
    }

    public void updateMerchantScore(String merchantId, double avgScore, int count) {
        try {
            ScoreUpdateRequest req = new ScoreUpdateRequest();
            req.setAvgScore(avgScore);
            req.setEvaluateCount(count);
            merchantClient.updateScore(merchantId, req);
        } catch (Exception e) {
            log.warn("回写店铺评分失败 merchantId={}: {}", merchantId, e.getMessage());
        }
    }

    // ------------------------------------------------------------ 行为

    public void recordBehavior(BehaviorEvent ev) {
        try {
            recommendClient.record(ev);
        } catch (Exception e) {
            log.warn("上报行为失败 type={}: {}", ev.getType(), e.getMessage());
        }
    }
}
