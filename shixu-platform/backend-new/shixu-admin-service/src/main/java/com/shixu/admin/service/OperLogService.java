package com.shixu.admin.service;

import com.shixu.admin.dto.LoginLogVO;
import com.shixu.admin.dto.OperLogVO;
import com.shixu.admin.entity.OperLog;
import com.shixu.common.BizException;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.PageResult;
import com.shixu.common.auth.CurrentUser;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 操作日志（写 oper_log）与登录日志（读 login_log） */
@Service
public class OperLogService {

    public static final Set<String> ACTIONS = Set.of(
            "AUDIT_REALNAME", "AUDIT_GOODS", "AUDIT_MERCHANT", "PUNISH_USER", "HANDLE_REPORT",
            "OFFLINE_GOODS", "OFFLINE_SERVICE", "SUSPEND_MERCHANT", "RESTORE_MERCHANT",
            "PUBLISH_ANNOUNCEMENT", "WITHDRAW_ANNOUNCEMENT", "REFRESH_CACHE", "BACKUP_DATA");

    private final MongoTemplate mongo;

    public OperLogService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /** 写一条操作日志（detail 1–300 字） */
    public void log(CurrentUser admin, String action, String targetType, String targetId, String detail) {
        if (!ACTIONS.contains(action)) {
            throw new IllegalStateException("未定义的操作日志类型: " + action);
        }
        String d = detail == null ? "" : detail.trim();
        if (d.isEmpty()) {
            d = action;
        }
        if (d.length() > 300) {
            d = d.substring(0, 300);
        }
        OperLog log = new OperLog();
        log.setAdminId(new ObjectId(admin.getId()));
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId != null && ObjectId.isValid(targetId) ? new ObjectId(targetId) : null);
        log.setDetail(d);
        log.setCreatedAt(DateTimeUtil.now());
        mongo.insert(log, "oper_log");
    }

    public PageResult<OperLogVO> list(String action, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        List<Criteria> ands = new ArrayList<>();
        if (action != null && !action.isBlank()) {
            if (!ACTIONS.contains(action.trim())) {
                throw BizException.badRequest("操作类型不正确");
            }
            ands.add(Criteria.where("action").is(action.trim()));
        }
        Criteria c = ands.isEmpty() ? new Criteria() : new Criteria().andOperator(ands.toArray(new Criteria[0]));
        long total = mongo.count(Query.query(c), OperLog.class, "oper_log");
        List<OperLog> logs = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), OperLog.class, "oper_log");
        // operator = 管理员昵称
        Set<ObjectId> adminIds = new HashSet<>();
        for (OperLog l : logs) {
            if (l.getAdminId() != null) {
                adminIds.add(l.getAdminId());
            }
        }
        Map<ObjectId, String> names = new HashMap<>();
        if (!adminIds.isEmpty()) {
            for (Document d : mongo.find(Query.query(Criteria.where("_id").in(adminIds)), Document.class, "user")) {
                names.put(d.getObjectId("_id"), d.getString("nickname"));
            }
        }
        List<OperLogVO> out = new ArrayList<>();
        for (OperLog l : logs) {
            OperLogVO v = new OperLogVO();
            v.setId(hex(l.getId()));
            v.setAdminId(hex(l.getAdminId()));
            v.setOperator(names.get(l.getAdminId()));
            v.setAction(l.getAction());
            v.setTargetType(l.getTargetType());
            v.setTargetId(hex(l.getTargetId()));
            v.setDetail(l.getDetail());
            v.setCreatedAt(l.getCreatedAt());
            out.add(v);
        }
        return PageResult.of(out, total, p, s);
    }

    public PageResult<LoginLogVO> loginLogs(Boolean success, Integer page, Integer size) {
        int p = PageResult.page(page);
        int s = PageResult.size(size);
        Criteria c = new Criteria();
        if (success != null) {
            c = Criteria.where("success").is(success);
        }
        long total = mongo.count(Query.query(c), Document.class, "login_log");
        List<Document> docs = mongo.find(Query.query(c)
                .with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id")))
                .skip(p * s).limit(s), Document.class, "login_log");
        List<LoginLogVO> out = new ArrayList<>();
        for (Document d : docs) {
            LoginLogVO v = new LoginLogVO();
            v.setId(hex(d.getObjectId("_id")));
            v.setUserId(hex(d.getObjectId("userId")));
            v.setPhone(d.getString("phone"));
            v.setSuccess(d.getBoolean("success"));
            v.setFailReason(d.getString("failReason"));
            v.setIp(d.getString("ip"));
            v.setUserAgent(d.getString("userAgent"));
            v.setCreatedAt(toLdt(d.get("createdAt")));
            out.add(v);
        }
        return PageResult.of(out, total, p, s);
    }

    static String hex(ObjectId id) {
        return id == null ? null : id.toHexString();
    }

    static LocalDateTime toLdt(Object v) {
        if (v instanceof Date d) {
            return LocalDateTime.ofInstant(d.toInstant(), DateTimeUtil.ZONE);
        }
        if (v instanceof LocalDateTime l) {
            return l;
        }
        return null;
    }
}
