package com.shixu.admin.service;

import com.shixu.common.BizException;
import com.shixu.common.DateTimeUtil;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 管理端数据统计：按日 / 周 / 月实时聚合，不单独建统计表。
 *  - 注册量 = 区间内 user.createdAt 数
 *  - 活跃用户数 = 区间内成功登录（login_log.success = true）的去重 userId 数
 *  - 发布量 = 区间内 goods.createdAt 数
 *  - 流转量 = 区间内履约完成（appoint.status = COMPLETED）的 fulfilledAt 数
 *  - 四种流转模式占比 = 区间内完成的物品预约按 tradeMode 分组；服务商成单量 = 完成的 SERVICE 预约数
 *  - 近 7 天趋势：每天注册 / 发布 / 成交（按日聚合）
 */
@Service
public class AdminStatsService {

    private static final List<String> MODE_ORDER = List.of("SELL", "RENT", "EXCHANGE", "DONATE");
    private static final Map<String, String> MODE_NAMES = Map.of(
            "SELL", "出售", "RENT", "出租", "EXCHANGE", "置换", "DONATE", "赠送");
    private static final DateTimeFormatter LABEL = DateTimeFormatter.ofPattern("M-d");

    private final MongoTemplate mongo;

    public AdminStatsService(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public Map<String, Object> stats(String range) {
        String r = (range == null || range.isBlank()) ? "month" : range.trim();
        if (!"day".equals(r) && !"week".equals(r) && !"month".equals(r)) {
            throw BizException.badRequest("统计范围只能是 day / week / month");
        }
        LocalDateTime now = DateTimeUtil.now();
        LocalDate today = now.toLocalDate();
        LocalDateTime start = switch (r) {
            case "day" -> today.atStartOfDay();
            case "week" -> today.minusDays(6).atStartOfDay();
            default -> today.minusDays(29).atStartOfDay();
        };

        List<Document> users = mongo.find(Query.query(new Criteria()), Document.class, "user");
        List<Document> goods = mongo.find(Query.query(new Criteria()), Document.class, "goods");
        List<Document> appoints = mongo.find(Query.query(Criteria.where("status").is("COMPLETED")), Document.class, "appoint");
        List<Document> loginLogs = mongo.find(Query.query(Criteria.where("success").is(true).and("createdAt").gte(start)),
                Document.class, "login_log");

        long registerCount = users.stream().map(d -> toLdt(d.get("createdAt"))).filter(t -> t != null && !t.isBefore(start)).count();
        long goodsCount = goods.stream().map(d -> toLdt(d.get("createdAt"))).filter(t -> t != null && !t.isBefore(start)).count();
        Set<String> activeUsers = new HashSet<>();
        for (Document d : loginLogs) {
            ObjectId userId = d.getObjectId("userId");
            if (userId != null) {
                activeUsers.add(userId.toHexString());
            }
        }
        long dealCount = 0;
        long merchantDeals = 0;
        Map<String, Long> modeCount = new HashMap<>();
        for (String m : MODE_ORDER) {
            modeCount.put(m, 0L);
        }
        for (Document d : appoints) {
            LocalDateTime fulfilled = toLdt(d.get("fulfilledAt"));
            if (fulfilled == null || fulfilled.isBefore(start)) {
                continue;
            }
            dealCount++;
            String mode = d.getString("tradeMode");
            if ("SERVICE".equals(mode)) {
                merchantDeals++;
            } else if (modeCount.containsKey(mode)) {
                modeCount.merge(mode, 1L, Long::sum);
            }
        }
        List<Map<String, Object>> modes = new ArrayList<>();
        for (String m : MODE_ORDER) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("tradeMode", m);
            item.put("name", MODE_NAMES.get(m));
            item.put("count", modeCount.get(m));
            modes.add(item);
        }

        // 近 7 天趋势
        Map<String, long[]> dayCounts = new HashMap<>();
        for (int i = 6; i >= 0; i--) {
            dayCounts.put(today.minusDays(i).toString(), new long[3]);
        }
        for (Document d : users) {
            LocalDateTime t = toLdt(d.get("createdAt"));
            if (t != null) {
                long[] c = dayCounts.get(DateTimeUtil.day(t));
                if (c != null) {
                    c[0]++;
                }
            }
        }
        for (Document d : goods) {
            LocalDateTime t = toLdt(d.get("createdAt"));
            if (t != null) {
                long[] c = dayCounts.get(DateTimeUtil.day(t));
                if (c != null) {
                    c[1]++;
                }
            }
        }
        for (Document d : appoints) {
            LocalDateTime t = toLdt(d.get("fulfilledAt"));
            if (t != null) {
                long[] c = dayCounts.get(DateTimeUtil.day(t));
                if (c != null) {
                    c[2]++;
                }
            }
        }
        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            long[] c = dayCounts.get(d.toString());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", LABEL.format(d));
            item.put("register", c[0]);
            item.put("goods", c[1]);
            item.put("deal", c[2]);
            trend.add(item);
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("range", r);
        res.put("registerCount", registerCount);
        res.put("activeCount", (long) activeUsers.size());
        res.put("goodsCount", goodsCount);
        res.put("dealCount", dealCount);
        res.put("modes", modes);
        res.put("merchantDeals", merchantDeals);
        res.put("trend", trend);
        return res;
    }

    /** 导出 CSV（带 BOM，Excel 可直接打开） */
    @SuppressWarnings("unchecked")
    public byte[] exportCsv(String range) {
        Map<String, Object> s = stats(range);
        StringBuilder sb = new StringBuilder();
        sb.append("指标,数值\n");
        sb.append("统计范围,").append(csv(s.get("range"))).append("\n");
        sb.append("注册量,").append(s.get("registerCount")).append("\n");
        sb.append("活跃用户数,").append(s.get("activeCount")).append("\n");
        sb.append("发布量,").append(s.get("goodsCount")).append("\n");
        sb.append("流转量,").append(s.get("dealCount")).append("\n");
        sb.append("服务商成单量,").append(s.get("merchantDeals")).append("\n");
        sb.append("\n流转模式,数量\n");
        for (Map<String, Object> m : (List<Map<String, Object>>) s.get("modes")) {
            sb.append(csv(m.get("name"))).append("(").append(csv(m.get("tradeMode"))).append("),").append(m.get("count")).append("\n");
        }
        sb.append("\n日期,注册,发布,成交\n");
        for (Map<String, Object> t : (List<Map<String, Object>>) s.get("trend")) {
            sb.append(csv(t.get("date"))).append(",").append(t.get("register")).append(",")
                    .append(t.get("goods")).append(",").append(t.get("deal")).append("\n");
        }
        byte[] body = sb.toString().getBytes(StandardCharsets.UTF_8);
        byte[] bom = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] out = new byte[bom.length + body.length];
        System.arraycopy(bom, 0, out, 0, bom.length);
        System.arraycopy(body, 0, out, bom.length, body.length);
        return out;
    }

    private static String csv(Object v) {
        String s = v == null ? "" : String.valueOf(v);
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private static LocalDateTime toLdt(Object v) {
        if (v instanceof Date d) {
            return LocalDateTime.ofInstant(d.toInstant(), DateTimeUtil.ZONE);
        }
        if (v instanceof LocalDateTime l) {
            return l;
        }
        return null;
    }
}
