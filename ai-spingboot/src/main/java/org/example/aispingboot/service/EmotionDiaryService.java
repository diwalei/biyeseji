package org.example.aispingboot.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import cn.hutool.core.util.StrUtil;
import org.example.aispingboot.DTO.command.EmotionDiaryCreateDTO;
import org.example.aispingboot.DTO.response.EmotionDiaryResponseDTO;
import org.example.aispingboot.entity.EmotionDiary;
import org.example.aispingboot.entity.User;
import org.example.aispingboot.mapper.EmotionDiaryMapper;
import org.example.aispingboot.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class EmotionDiaryService {

    @Autowired
    private EmotionDiaryMapper emotionDiaryMapper;

    @Autowired
    private UserMapper userMapper;

    /**
     * 保存情绪日记。
     * 表上有 (user_id, diary_date) 唯一键，所以同一天重复提交时做更新，而不是直接插入报错。
     */
    @Transactional(rollbackFor = Exception.class)
    public EmotionDiary saveDiary(Long userId, EmotionDiaryCreateDTO commandDTO) {
        EmotionDiary exist = emotionDiaryMapper.selectOne(new LambdaQueryWrapper<EmotionDiary>()
                .eq(EmotionDiary::getUserId, userId)
                .eq(EmotionDiary::getDiaryDate, commandDTO.getDiaryDate()));

        EmotionDiary diary = exist == null ? new EmotionDiary() : exist;
        diary.setUserId(userId);
        diary.setDiaryDate(commandDTO.getDiaryDate());
        diary.setMoodScore(commandDTO.getMoodScore());
        diary.setDominantEmotion(commandDTO.getDominantEmotion());
        diary.setEmotionTriggers(commandDTO.getEmotionTriggers());
        diary.setDiaryContent(commandDTO.getDiaryContent());
        diary.setSleepQuality(commandDTO.getSleepQuality());
        diary.setStressLevel(commandDTO.getStressLevel());

        if (exist == null) {
            emotionDiaryMapper.insert(diary);
        } else {
            // 内容变了，之前的 AI 分析就作废
            diary.setAiEmotionAnalysis(null);
            diary.setAiAnalysisUpdatedAt(null);
            emotionDiaryMapper.updateById(diary);
        }
        return diary;
    }

    /**
     * 后台分页查询，支持按用户ID、情绪评分区间筛选
     */
    public Page<EmotionDiaryResponseDTO> pageForAdmin(long current, long size, Long userId, String moodScoreRange) {
        LambdaQueryWrapper<EmotionDiary> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(EmotionDiary::getUserId, userId);
        }
        if (moodScoreRange != null && moodScoreRange.contains("-")) {
            String[] parts = moodScoreRange.split("-");
            try {
                int min = Integer.parseInt(parts[0].trim());
                int max = Integer.parseInt(parts[1].trim());
                wrapper.between(EmotionDiary::getMoodScore, min, max);
            } catch (NumberFormatException ignored) {
                // 参数不合法就不加这个条件，避免整个列表查不出来
            }
        }
        wrapper.orderByDesc(EmotionDiary::getDiaryDate).orderByDesc(EmotionDiary::getId);

        Page<EmotionDiary> page = emotionDiaryMapper.selectPage(new Page<>(current, size), wrapper);

        // 批量补上用户名、昵称，避免 N+1 查询
        List<Long> userIds = page.getRecords().stream()
                .map(EmotionDiary::getUserId)
                .distinct()
                .collect(Collectors.toList());

        Map<Long, User> userMap = userIds.isEmpty()
                ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(User::getId, Function.identity()));

        List<EmotionDiaryResponseDTO> records = page.getRecords().stream()
                .map(diary -> toResponseDTO(diary, userMap.get(diary.getUserId())))
                .collect(Collectors.toList());

        Page<EmotionDiaryResponseDTO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(records);
        return result;
    }

    /**
     * 当前用户的历史日记（按月可选筛选）
     */
    public Page<EmotionDiary> pageMyDiaries(long current, long size, Long userId, String month) {
        LambdaQueryWrapper<EmotionDiary> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EmotionDiary::getUserId, userId);
        if (StrUtil.isNotBlank(month)) {
            try {
                LocalDate start = LocalDate.parse(month + "-01");
                wrapper.ge(EmotionDiary::getDiaryDate, start)
                        .lt(EmotionDiary::getDiaryDate, start.plusMonths(1));
            } catch (Exception ignored) {
                // month 格式不对就不过滤，返回全部历史
            }
        }
        wrapper.orderByDesc(EmotionDiary::getDiaryDate).orderByDesc(EmotionDiary::getId);
        return emotionDiaryMapper.selectPage(new Page<>(current, size), wrapper);
    }

    /**
     * 查某一天是否已经写过日记（页面初始化时回填用）
     */
    public EmotionDiary getByDate(Long userId, LocalDate date) {
        return emotionDiaryMapper.selectOne(new LambdaQueryWrapper<EmotionDiary>()
                .eq(EmotionDiary::getUserId, userId)
                .eq(EmotionDiary::getDiaryDate, date));
    }

    /**
     * 删除情绪日记
     */
    public boolean removeById(Long id) {
        return emotionDiaryMapper.deleteById(id) > 0;
    }

    private EmotionDiaryResponseDTO toResponseDTO(EmotionDiary diary, User user) {
        EmotionDiaryResponseDTO dto = new EmotionDiaryResponseDTO();
        dto.setId(diary.getId());
        dto.setUserId(diary.getUserId());
        if (user != null) {
            dto.setUsername(user.getUsername());
            dto.setNickname(user.getNickname());
        }
        dto.setDiaryDate(diary.getDiaryDate());
        dto.setMoodScore(diary.getMoodScore());
        dto.setDominantEmotion(diary.getDominantEmotion());
        dto.setEmotionTriggers(diary.getEmotionTriggers());
        dto.setDiaryContent(diary.getDiaryContent());
        dto.setSleepQuality(diary.getSleepQuality());
        dto.setStressLevel(diary.getStressLevel());
        dto.setAiEmotionAnalysis(diary.getAiEmotionAnalysis());
        dto.setAiAnalysisUpdatedAt(diary.getAiAnalysisUpdatedAt());
        dto.setCreatedAt(diary.getCreatedAt());
        dto.setUpdatedAt(diary.getUpdatedAt());
        return dto;
    }
}
