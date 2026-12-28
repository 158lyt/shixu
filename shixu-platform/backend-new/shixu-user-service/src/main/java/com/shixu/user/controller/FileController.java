package com.shixu.user.controller;

import com.shixu.common.BizException;
import com.shixu.common.annotation.PublicApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.regex.Pattern;

/** 图片访问：GET /files/{yyyy}/{MM}/{name}（网关 /api/files/** 去掉 /api 后转发到这里），公开可访问 */
@PublicApi
@RestController
public class FileController {

    private static final Pattern SEG_YEAR = Pattern.compile("^\\d{4}$");
    private static final Pattern SEG_MONTH = Pattern.compile("^\\d{2}$");
    private static final Pattern SEG_NAME = Pattern.compile("^[a-f0-9]{32}\\.(jpg|jpeg|png)$");

    @Value("${shixu.upload-dir:./upload}")
    private String uploadDir;

    @GetMapping("/files/{yyyy}/{mm}/{name}")
    public ResponseEntity<Resource> file(@PathVariable String yyyy, @PathVariable String mm,
                                         @PathVariable String name) {
        if (!SEG_YEAR.matcher(yyyy).matches() || !SEG_MONTH.matcher(mm).matches()
                || !SEG_NAME.matcher(name).matches()) {
            throw BizException.notFound("文件不存在");
        }
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path target = root.resolve(yyyy).resolve(mm).resolve(name).normalize();
        if (!target.startsWith(root) || !Files.exists(target)) {
            throw BizException.notFound("文件不存在");
        }
        MediaType type = name.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok()
                .contentType(type)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)))
                .body(new FileSystemResource(target));
    }
}
