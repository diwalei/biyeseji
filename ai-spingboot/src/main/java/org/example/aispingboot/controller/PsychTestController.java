package org.example.aispingboot.controller;

import com.auth0.jwt.interfaces.DecodedJWT;
import jakarta.validation.Valid;
import org.example.aispingboot.DTO.command.PsychTestRecordSaveDTO;
import org.example.aispingboot.DTO.response.PsychTestRecordDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.service.PsychTestService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 心理测评记录
 * <p>
 * 题目都在前端（src/data/psychTests.js），前端算好分数后调这两个接口保存与回看。
 */
@RestController
@RequestMapping("/api/psych-test")
public class PsychTestController {

    @Autowired
    private PsychTestService psychTestService;

    /**
     * 保存一次测评结果
     */
    @PostMapping("/record")
    public Result<PsychTestRecordDTO> save(@Valid @RequestBody PsychTestRecordSaveDTO saveDTO) {
        Long userId = currentUserId();
        if (userId == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        return Result.ok(psychTestService.save(userId, saveDTO));
    }

    /**
     * 我的测评记录
     */
    @GetMapping("/records/my")
    public Result<List<PsychTestRecordDTO>> myRecords() {
        Long userId = currentUserId();
        if (userId == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        return Result.ok(psychTestService.records(userId));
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
