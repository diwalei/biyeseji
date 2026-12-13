package org.example.aispingboot.DTO.command;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 提交情绪日记的请求参数
 */
@Data
public class EmotionDiaryCreateDTO {

    @NotNull(message = "记录日期不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate diaryDate;

    @NotNull(message = "情绪评分不能为空")
    @Min(value = 1, message = "情绪评分最低为1分")
    @Max(value = 10, message = "情绪评分最高为10分")
    private Integer moodScore;

    @Size(max = 50, message = "主要情绪长度不能超过50个字符")
    private String dominantEmotion;

    @Size(max = 1000, message = "情绪触发因素长度不能超过1000个字符")
    private String emotionTriggers;

    @Size(max = 2000, message = "日记内容长度不能超过2000个字符")
    private String diaryContent;

    @Min(value = 1, message = "睡眠质量取值范围为1-5")
    @Max(value = 5, message = "睡眠质量取值范围为1-5")
    private Integer sleepQuality;

    @Min(value = 1, message = "压力水平取值范围为1-5")
    @Max(value = 5, message = "压力水平取值范围为1-5")
    private Integer stressLevel;
}
