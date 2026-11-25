package com.housekeeping.service;

import com.housekeeping.common.BizException;
import com.housekeeping.common.UserContext;
import com.housekeeping.entity.SysFile;
import com.housekeeping.mapper.SysFileMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 文件上传：保存到项目根 uploads/<bizType>/yyyyMM/，数据库记录相对路径。
 * 只接受图片与常见文档，扩展名与 MIME 同时校验（需求第六章安全要求）。
 */
@Service
public class FileService {

    private static final List<String> IMAGE_EXT = Arrays.asList("jpg", "jpeg", "png", "webp", "gif");
    private static final List<String> DOC_EXT = Arrays.asList("pdf", "doc", "docx", "xls", "xlsx");

    private final SysFileMapper fileMapper;

    @Value("${app.upload-dir:./uploads}")
    private String uploadDir;

    public FileService(SysFileMapper fileMapper) {
        this.fileMapper = fileMapper;
    }

    public Map<String, Object> upload(MultipartFile file, String bizType) {
        if (file == null || file.isEmpty()) {
            throw new BizException(400, "请选择要上传的文件");
        }
        String origin = file.getOriginalFilename() == null ? "file" : file.getOriginalFilename();
        String ext = origin.contains(".")
                ? origin.substring(origin.lastIndexOf('.') + 1).toLowerCase() : "";
        if (!IMAGE_EXT.contains(ext) && !DOC_EXT.contains(ext)) {
            throw new BizException(400, "只支持图片（jpg/png/webp）或文档（pdf/doc/xlsx）");
        }
        String mime = file.getContentType() == null ? "" : file.getContentType();
        if (IMAGE_EXT.contains(ext) && !mime.startsWith("image/")) {
            throw new BizException(400, "文件类型与扩展名不符");
        }
        String biz = (bizType == null || bizType.isBlank()) ? "common" : bizType.replaceAll("[^a-zA-Z_]", "");
        String sub = biz + "/" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;

        Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
        // 兜底：工作目录在 backend/ 下时，落到上一级的 uploads（与静态映射保持一致）
        if (!Files.exists(base) && Files.exists(Paths.get("..").resolve("uploads"))) {
            base = Paths.get("..").resolve("uploads").toAbsolutePath().normalize();
        }
        try {
            Path dir = base.resolve(sub);
            Files.createDirectories(dir);
            Path target = dir.resolve(name);
            file.transferTo(target.toFile());

            SysFile row = new SysFile();
            row.setBizType(biz);
            row.setOriginName(origin);
            row.setStoragePath("/uploads/" + sub + "/" + name);
            row.setFileSize(file.getSize());
            row.setMimeType(mime);
            row.setUploaderId(UserContext.getOrNull() == null ? null : UserContext.userId());
            row.setCreateTime(LocalDateTime.now());
            fileMapper.insert(row);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("fileId", row.getId());
            data.put("url", row.getStoragePath());
            data.put("size", row.getFileSize());
            return data;
        } catch (IOException e) {
            throw new BizException(500, "文件保存失败：" + e.getMessage());
        }
    }
}
