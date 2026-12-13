package org.example.aispingboot.controller;

import com.auth0.jwt.interfaces.DecodedJWT;
import org.example.aispingboot.DTO.FileInfoDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.service.FileService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/file")
public class FileController {

    @Autowired
    private FileService fileService;

    /**
     * 通用文件上传（目前用于文章封面）
     */
    @PostMapping("/upload")
    public Result<FileInfoDTO> upload(@RequestParam("file") MultipartFile file,
                                      @RequestParam(required = false) String businessType,
                                      @RequestParam(required = false) String businessId,
                                      @RequestParam(required = false) String businessField) {
        try {
            FileInfoDTO info = fileService.upload(file, businessType, businessId, businessField, currentUserId());
            return Result.ok(info);
        } catch (IllegalArgumentException e) {
            return Result.error(ResultCode.FILE_UPLOAD_FAILED.getCode(), e.getMessage(), null);
        } catch (IOException e) {
            return Result.error(ResultCode.FILE_SAVE_FAILED.getCode(), "文件保存失败：" + e.getMessage(), null);
        }
    }

    private Long currentUserId() {
        try {
            String token = JwtTokenUtil.getCurrentToken();
            DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
            return jwt.getClaim("userId").asLong();
        } catch (Exception e) {
            return null;
        }
    }
}
