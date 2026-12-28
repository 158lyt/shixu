package com.shixu.admin.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shixu.admin.feign.FeignCaller;
import com.shixu.admin.feign.GoodsAdminClient;
import com.shixu.admin.feign.RecommendAdminClient;
import com.shixu.common.BizException;
import com.shixu.common.DateTimeUtil;
import com.shixu.common.ErrorCode;
import com.shixu.common.auth.CurrentUser;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 系统维护：
 *  - 刷新缓存：清理物品列表缓存（goods-service）与首页推荐缓存（recommend-service）
 *  - 数据备份：把 16 个集合导出为 JSON 文件存到本地 backup 目录，每条备份附 meta.json 记录
 *    （记录字段：id、createdAt、operator、type、collections、size、status）；不新增数据库集合
 */
@Slf4j
@Service
public class AdminMaintenanceService {

    public static final List<String> COLLECTIONS = List.of(
            "user", "goods", "collect", "want_buy", "behavior", "appoint", "evaluate", "chat_record",
            "notice", "merchant", "service_item", "report", "announcement", "oper_log", "login_log", "sensitive_word");

    private final MongoTemplate mongo;
    private final OperLogService operLogService;
    private final GoodsAdminClient goodsAdminClient;
    private final RecommendAdminClient recommendAdminClient;
    private final FeignCaller feignCaller;
    private final ObjectMapper objectMapper;

    @Value("${shixu.backup-dir:./backup}")
    private String backupDir;

    public AdminMaintenanceService(MongoTemplate mongo, OperLogService operLogService,
                                   GoodsAdminClient goodsAdminClient, RecommendAdminClient recommendAdminClient,
                                   FeignCaller feignCaller, ObjectMapper objectMapper) {
        this.mongo = mongo;
        this.operLogService = operLogService;
        this.goodsAdminClient = goodsAdminClient;
        this.recommendAdminClient = recommendAdminClient;
        this.feignCaller = feignCaller;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 刷新缓存

    public Map<String, Object> refreshCache(CurrentUser cu) {
        // 清物品列表 / 分类缓存（失败直接报错）
        feignCaller.call(goodsAdminClient::evictGoodsCache);
        // 清首页推荐缓存（尽力而为）
        try {
            recommendAdminClient.evict();
        } catch (Exception e) {
            log.warn("清理推荐缓存失败: {}", e.getMessage());
        }
        operLogService.log(cu, "REFRESH_CACHE", "SYSTEM", null, "清理首页推荐、列表、分类缓存");
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("message", "缓存已刷新");
        return res;
    }

    // ------------------------------------------------------------ 数据备份

    public Map<String, Object> manualBackup(CurrentUser cu) {
        Map<String, Object> res = doBackup("手动", cu.getNickname(), cu.getId());
        operLogService.log(cu, "BACKUP_DATA", "SYSTEM", null,
                "手动备份全部 " + COLLECTIONS.size() + " 个集合，备份编号 " + res.get("backupId"));
        return res;
    }

    /** 每天凌晨 3 点自动备份一次 */
    @Scheduled(cron = "0 0 3 * * ?")
    public void autoBackup() {
        try {
            Map<String, Object> res = doBackup("自动", "SYSTEM", null);
            log.info("自动备份完成 backupId={}", res.get("backupId"));
        } catch (Exception e) {
            log.warn("自动备份失败: {}", e.getMessage());
        }
    }

    private Map<String, Object> doBackup(String type, String operator, String operatorId) {
        LocalDateTime now = DateTimeUtil.now();
        String backupId = "bk-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(now);
        Path dir = Paths.get(backupDir).toAbsolutePath().normalize().resolve(backupId);
        try {
            Files.createDirectories(dir);
            long total = 0;
            for (String c : COLLECTIONS) {
                List<Document> docs = mongo.find(new Query(), Document.class, c);
                StringBuilder sb = new StringBuilder("[\n");
                for (int i = 0; i < docs.size(); i++) {
                    sb.append(docs.get(i).toJson());
                    sb.append(i < docs.size() - 1 ? ",\n" : "\n");
                }
                sb.append("]");
                byte[] bytes = sb.toString().getBytes(StandardCharsets.UTF_8);
                Files.write(dir.resolve(c + ".json"), bytes);
                total += bytes.length;
            }
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("id", backupId);
            meta.put("createdAt", now);
            meta.put("operator", operator);
            meta.put("operatorId", operatorId);
            meta.put("type", type);
            meta.put("collections", COLLECTIONS);
            meta.put("sizeBytes", total);
            meta.put("size", humanSize(total));
            meta.put("status", "SUCCESS");
            objectMapper.writeValue(dir.resolve("meta.json").toFile(), meta);
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("message", "备份完成");
            res.put("backupId", backupId);
            res.put("createdAt", now);
            return res;
        } catch (Exception e) {
            log.error("数据备份失败", e);
            throw new BizException(ErrorCode.SERVER_ERROR, "数据备份失败，请稍后重试");
        }
    }

    public List<Map<String, Object>> backups() {
        Path root = Paths.get(backupDir).toAbsolutePath().normalize();
        List<Map<String, Object>> out = new ArrayList<>();
        if (!Files.isDirectory(root)) {
            return out;
        }
        try (DirectoryStream<Path> ds = Files.newDirectoryStream(root)) {
            for (Path p : ds) {
                Path meta = p.resolve("meta.json");
                if (Files.isRegularFile(meta)) {
                    try {
                        Map<String, Object> m = objectMapper.readValue(meta.toFile(),
                                new TypeReference<Map<String, Object>>() {
                                });
                        out.add(m);
                    } catch (IOException e) {
                        log.warn("读取备份记录失败 {}: {}", meta, e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            log.warn("扫描备份目录失败: {}", e.getMessage());
        }
        out.sort(Comparator.comparing((Map<String, Object> m) -> String.valueOf(m.get("id"))).reversed());
        return out;
    }

    private static String humanSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0);
        }
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0);
    }
}
