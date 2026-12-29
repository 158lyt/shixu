package com.shixu.common.auth;

import com.shixu.common.BizException;
import com.shixu.common.ErrorCode;
import com.shixu.common.annotation.PublicApi;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 统一登录态校验（每个业务服务通用）：
 *  - 从 Authorization: Bearer &lt;token&gt; 解析 token，去 Redis 查 shixu:token:{token} -> userId
 *  - 查到后从共享库 user 集合读取角色、实名状态、账号状态，写入请求属性 currentUser / token
 *  - 标了 @PublicApi 的接口或 /internal/** 无需登录（带了有效 token 仍会识别当前用户）
 *  - 未登录访问受保护接口 -> 401；BANNED 账号访问受保护接口 -> 403
 */
@Slf4j
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ATTR_CURRENT_USER = "currentUser";
    public static final String ATTR_TOKEN = "token";
    public static final String TOKEN_PREFIX = "shixu:token:";

    private final StringRedisTemplate redis;
    private final MongoTemplate mongo;
    private final String internalSecret;

    public AuthInterceptor(StringRedisTemplate redis, MongoTemplate mongo, String internalSecret) {
        this.redis = redis;
        this.mongo = mongo;
        this.internalSecret = internalSecret;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod hm)) {
            return true;
        }
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        // 内部接口（/internal/**）只允许携带统一内部密钥的 Feign 服务间调用访问
        if (isInternal(path)) {
            String given = request.getHeader(InternalAuth.HEADER);
            if (internalSecret == null || internalSecret.isBlank() || !internalSecret.equals(given)) {
                throw new BizException(ErrorCode.FORBIDDEN, "内部接口仅限服务间调用");
            }
        }
        boolean open = isOpen(hm, path);

        String token = extractToken(request);
        CurrentUser cu = null;
        if (token != null) {
            String userId = null;
            try {
                userId = redis.opsForValue().get(TOKEN_PREFIX + token);
            } catch (Exception e) {
                // Redis 不可用时按未登录处理，受保护接口返回 401，不抛 500
                log.warn("Redis 不可用，登录态校验降级: {}", e.getMessage());
            }
            if (userId != null) {
                cu = loadUser(userId);
                if (cu != null) {
                    request.setAttribute(ATTR_CURRENT_USER, cu);
                    request.setAttribute(ATTR_TOKEN, token);
                }
            }
        }
        if (open) {
            return true;
        }
        if (cu == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
        if (cu.isBanned()) {
            throw new BizException(ErrorCode.ACCOUNT_BANNED, "账号已被封禁，请联系管理员");
        }
        return true;
    }

    /** 内部接口路径：/internal 或 /internal/**（需先通过内部密钥校验） */
    private boolean isInternal(String path) {
        return "/internal".equals(path) || path.startsWith("/internal/");
    }

    /** 公开接口：/error、@PublicApi 标注的方法或类（/internal/** 在 preHandle 中单独校验内部密钥） */
    private boolean isOpen(HandlerMethod hm, String path) {
        if (isInternal(path) || "/error".equals(path)) {
            return true;
        }
        if (hm.hasMethodAnnotation(PublicApi.class)) {
            return true;
        }
        return hm.getBeanType().isAnnotationPresent(PublicApi.class);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null) {
            return null;
        }
        header = header.trim();
        if (header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String t = header.substring(7).trim();
            return t.isEmpty() ? null : t;
        }
        return null;
    }

    private CurrentUser loadUser(String userId) {
        if (!ObjectId.isValid(userId)) {
            return null;
        }
        Document doc = mongo.findOne(Query.query(Criteria.where("_id").is(new ObjectId(userId))), Document.class, "user");
        if (doc == null) {
            return null;
        }
        CurrentUser cu = new CurrentUser();
        cu.setId(doc.getObjectId("_id").toHexString());
        cu.setNickname(doc.getString("nickname"));
        cu.setRole(doc.getString("role"));
        cu.setRealNameStatus(doc.getString("realNameStatus"));
        cu.setStatus(doc.getString("status"));
        cu.setCampus(doc.getString("campus"));
        cu.setSchool(doc.getString("school"));
        Document privacy = doc.get("privacy", Document.class);
        cu.setShowBuilding(privacy == null || !Boolean.FALSE.equals(privacy.getBoolean("showBuilding")));
        return cu;
    }
}
