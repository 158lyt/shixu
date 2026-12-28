package com.shixu.user.service;

import com.shixu.common.BizException;
import com.shixu.common.DateTimeUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

/**
 * 图片上传：存服务器本地磁盘 upload/yyyy/MM/uuid.ext，库里只保存相对访问路径。
 * 返回的 url 形如 /api/files/2026/12/xxxx.jpg，经网关 -> 用户服务 /files/** 读取，
 * 开发时前端的 /api 代理可以直接访问，不需要额外配置。
 */
@Service
public class FileStorageService {

    private static final long MAX_SIZE = 5L * 1024 * 1024;

    @Value("${shixu.upload-dir:./upload}")
    private String uploadDir;

    public String store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest("请选择图片");
        }
        if (file.getSize() > MAX_SIZE) {
            throw BizException.badRequest("单张图片不能超过 5MB");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0 && dot < original.length() - 1) {
            ext = original.substring(dot + 1).toLowerCase(Locale.ROOT);
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        boolean extOk = ext.equals("jpg") || ext.equals("jpeg") || ext.equals("png");
        boolean typeOk = contentType.equals("image/jpeg") || contentType.equals("image/jpg")
                || contentType.equals("image/png");
        if (!extOk && !typeOk) {
            throw BizException.badRequest("仅支持 JPG / PNG 格式图片");
        }
        if (!extOk) {
            ext = contentType.contains("png") ? "png" : "jpg";
        }

        LocalDateTime now = DateTimeUtil.now();
        String yyyy = String.format("%04d", now.getYear());
        String mm = String.format("%02d", now.getMonthValue());
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ("jpeg".equals(ext) ? "jpg" : ext);
        Path dir = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(yyyy).resolve(mm);
        try {
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(name));
        } catch (IOException e) {
            throw new BizException(50000, "图片保存失败，请稍后重试");
        }
        return "/api/files/" + yyyy + "/" + mm + "/" + name;
    }
}
