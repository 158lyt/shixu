package com.shixu.goods.feign;

import com.shixu.common.Result;
import com.shixu.common.dto.UserBrief;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 用户信息查询封装：调用用户服务 Feign；不可用时降级为空（列表仍能返回） */
@Slf4j
@Component
public class UserDirectory {

    private final UserClient userClient;

    public UserDirectory(UserClient userClient) {
        this.userClient = userClient;
    }

    public UserBrief one(String userId) {
        if (userId == null) {
            return null;
        }
        try {
            Result<UserBrief> r = userClient.get(userId);
            if (r != null && r.getCode() == 0) {
                return r.getData();
            }
        } catch (Exception e) {
            log.warn("调用用户服务获取用户信息失败 userId={}: {}", userId, e.getMessage());
        }
        return null;
    }

    public Map<String, UserBrief> batch(Collection<String> ids) {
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
}
