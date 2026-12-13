package org.example.aispingboot.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.example.aispingboot.DTO.command.PsychTestRecordSaveDTO;
import org.example.aispingboot.DTO.response.PsychTestRecordDTO;
import org.example.aispingboot.exception.BusinessException;
import org.example.aispingboot.entity.PsychTestRecord;
import org.example.aispingboot.mapper.PsychTestRecordMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 心理测评记录
 * <p>
 * 计分逻辑已经挪到前端（src/data/psychTests.js 的 scoreTest），
 * 后端这里只做两件事：保存一次结果、查某个用户的全部记录。
 */
@Service
public class PsychTestService {

    @Autowired
    private PsychTestRecordMapper recordMapper;

    /**
     * 保存一次测评结果
     */
    public PsychTestRecordDTO save(Long userId, PsychTestRecordSaveDTO dto) {
        if (dto.getAnswers() == null || dto.getAnswers().isEmpty()) {
            throw new BusinessException("作答内容不能为空");
        }
        if (dto.getTotalScore() == null || dto.getMaxScore() == null) {
            throw new BusinessException("缺少分数信息");
        }
        if (dto.getTotalScore() < 0 || dto.getTotalScore() > dto.getMaxScore()) {
            throw new BusinessException("分数不在合理范围内");
        }

        PsychTestRecord record = new PsychTestRecord();
        record.setUserId(userId);
        record.setTestCode(dto.getTestCode());
        record.setTestName(dto.getTestName());
        record.setTotalScore(dto.getTotalScore());
        record.setMaxScore(dto.getMaxScore());
        record.setLevel(dto.getLevel());
        record.setLevelText(dto.getLevelText());
        record.setRiskFlag(dto.getRiskFlag() == null ? 0 : dto.getRiskFlag());
        record.setAnswers(JSONUtil.toJsonStr(dto.getAnswers()));
        record.setCreatedAt(LocalDateTime.now());
        recordMapper.insert(record);

        return toDTO(record);
    }

    /**
     * 我的测评记录（按时间倒序）
     */
    public List<PsychTestRecordDTO> records(Long userId) {
        List<PsychTestRecord> records = recordMapper.selectList(
                new LambdaQueryWrapper<PsychTestRecord>()
                        .eq(PsychTestRecord::getUserId, userId)
                        .orderByDesc(PsychTestRecord::getCreatedAt));
        List<PsychTestRecordDTO> result = new ArrayList<>();
        for (PsychTestRecord record : records) {
            result.add(toDTO(record));
        }
        return result;
    }

    private PsychTestRecordDTO toDTO(PsychTestRecord record) {
        PsychTestRecordDTO dto = new PsychTestRecordDTO();
        dto.setId(record.getId());
        dto.setTestCode(record.getTestCode());
        dto.setTestName(record.getTestName());
        dto.setTotalScore(record.getTotalScore());
        dto.setMaxScore(record.getMaxScore());
        dto.setLevel(record.getLevel());
        dto.setLevelText(record.getLevelText());
        dto.setRiskFlag(record.getRiskFlag());
        dto.setCreatedAt(record.getCreatedAt());
        return dto;
    }
}
