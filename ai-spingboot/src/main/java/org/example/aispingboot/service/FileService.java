package org.example.aispingboot.service;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import org.example.aispingboot.DTO.FileInfoDTO;
import org.example.aispingboot.entity.SysFileInfo;
import org.example.aispingboot.mapper.SysFileInfoMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class FileService {

    // 允许的图片后缀
    private static final List<String> IMAGE_EXT = List.of("jpg", "jpeg", "png", "gif", "webp", "bmp");
    private static final long MAX_SIZE = 5 * 1024 * 1024L;

    @Autowired
    private SysFileInfoMapper fileInfoMapper;

    // 上传根目录，见 application.yml 的 app.upload.path
    @Value("${app.upload.path:./files/}")
    private String uploadPath;

    public FileInfoDTO upload(MultipartFile file, String businessType, String businessId,
                              String businessField, Long userId) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传的文件为空");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new IllegalArgumentException("图片大小不能超过5MB");
        }

        String originalName = StrUtil.blankToDefault(file.getOriginalFilename(), "unknown");
        String ext = FileUtil.extName(originalName);
        ext = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
        if (!IMAGE_EXT.contains(ext)) {
            throw new IllegalArgumentException("只支持图片格式：" + String.join("/", IMAGE_EXT));
        }

        // 一级目录用业务类型，例如 article / user_avatar
        String dirName = StrUtil.isBlank(businessType) ? "common" : businessType.toLowerCase(Locale.ROOT);
        String fileName = IdUtil.simpleUUID() + "." + ext;

        File dir = new File(uploadPath, dirName).getAbsoluteFile();
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("无法创建上传目录：" + dir.getAbsolutePath());
        }
        // 注意：transferTo 传相对路径会被解析到 Tomcat 临时目录下，必须用绝对路径
        File dest = new File(dir, fileName).getAbsoluteFile();
        file.transferTo(dest);

        SysFileInfo info = new SysFileInfo();
        info.setOriginalName(originalName);
        // 存成浏览器可直接访问的相对路径
        info.setFilePath("/files/" + dirName + "/" + fileName);
        info.setFileSize(file.getSize());
        info.setFileType(ext);
        info.setBusinessType(businessType);
        info.setBusinessId(businessId);
        info.setBusinessField(businessField);
        info.setUploadUserId(userId);
        info.setIsTemp(false);
        info.setStatus(1);
        info.setCreateTime(LocalDateTime.now());
        fileInfoMapper.insert(info);

        FileInfoDTO dto = new FileInfoDTO();
        dto.setId(info.getId());
        dto.setOriginalName(info.getOriginalName());
        dto.setFilePath(info.getFilePath());
        dto.setFileSize(info.getFileSize());
        dto.setFileType(info.getFileType());
        dto.setBusinessType(info.getBusinessType());
        dto.setBusinessId(info.getBusinessId());
        dto.setBusinessField(info.getBusinessField());
        dto.setCreateTime(info.getCreateTime());
        return dto;
    }
}
