package org.example.aispingboot.DTO;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件上传返回对象
 */
@Data
public class FileInfoDTO {

    private Long id;

    // 原始文件名
    private String originalName;

    // 可直接访问的相对路径，形如 /files/article/xxx.png
    private String filePath;

    private Long fileSize;

    private String fileType;

    private String businessType;

    private String businessId;

    private String businessField;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
