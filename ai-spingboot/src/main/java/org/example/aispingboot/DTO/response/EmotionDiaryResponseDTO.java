package org.example.aispingboot.DTO.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 后台情绪日志列表/详情返回对象（带用户信息）
 */
@Data
public class EmotionDiaryResponseDTO {
    private Long id;
    private Long userId;
    // 用户信息
    private String username;
    private String nickname;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate diaryDate;

    private Integer moodScore;
    private String dominantEmotion;
    private String emotionTriggers;
    private String diaryContent;
    private Integer sleepQuality;
    private Integer stressLevel;
    private String aiEmotionAnalysis;
    private LocalDateTime aiAnalysisUpdatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
