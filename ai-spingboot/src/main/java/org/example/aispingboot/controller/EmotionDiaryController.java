package org.example.aispingboot.controller;

import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
import org.example.aispingboot.DTO.command.EmotionDiaryCreateDTO;
import org.example.aispingboot.DTO.query.EmotionDiaryQueryDTO;
import org.example.aispingboot.DTO.response.EmotionDiaryResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.entity.EmotionDiary;
import org.example.aispingboot.service.EmotionDiaryService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/emotion-diary")
public class EmotionDiaryController {

    @Autowired
    private EmotionDiaryService emotionDiaryService;

    /**
     * 用户提交今日情绪日记（同一天重复提交会覆盖更新）
     */
    @PostMapping
    public Result<EmotionDiary> submit(@Valid @RequestBody EmotionDiaryCreateDTO createDTO) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        return Result.ok(emotionDiaryService.saveDiary(userId, createDTO));
    }

    /**
     * 后台情绪日志分页列表
     */
    @GetMapping("/admin/page")
    public Result<Page<EmotionDiaryResponseDTO>> adminPage(@ModelAttribute EmotionDiaryQueryDTO query) {
        return Result.ok(emotionDiaryService.pageForAdmin(
                query.resolveCurrent(), query.resolveSize(), query.getUserId(), query.getMoodScreRange()));
    }

    /**
     * 后台删除某条情绪日志
     */
    @DeleteMapping("/admin/{id}")
    public Result<Void> adminDelete(@PathVariable Long id) {
        if (emotionDiaryService.removeById(id)) {
            return Result.ok();
        }
        return Result.error(ResultCode.ERROR.getCode(), "记录不存在或已被删除", null);
    }

    /**
     * 我的历史日记（分页），month 形如 2026-11
     */
    @GetMapping("/my/page")
    public Result<Page<EmotionDiary>> myPage(@ModelAttribute EmotionDiaryQueryDTO query) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        return Result.ok(emotionDiaryService.pageMyDiaries(
                query.resolveCurrent(), query.resolveSize(), userId, query.getMonth()));
    }

    /**
     * 查询某一天是否已经记录过，用于页面初始化时回填表单
     */
    @GetMapping("/my/date/{date}")
    public Result<EmotionDiary> myDiaryOfDay(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Long userId = getCurrentUserId();
        if (userId == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        return Result.ok(emotionDiaryService.getByDate(userId, date));
    }

    private Long getCurrentUserId() {
        try {
            String token = JwtTokenUtil.getCurrentToken();
            DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
            return jwt.getClaim("userId").asLong();
        } catch (Exception e) {
            return null;
        }
    }
}
