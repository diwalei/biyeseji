package org.example.aispingboot.DTO.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 情绪花园数据（前台咨询页左侧）
 */
@Data
public class EmotionAnalysisDTO {
    // 主要情绪
    private String primaryEmotion = "中性";
    // 情绪评分 0-100
    private Integer emotionScore = 50;
    // 是否为负面情绪
    private Boolean isNegative = false;
    // 风险等级 0正常 1关注 2预警 3危机
    private Integer riskLevel = 0;
    // 温暖建议
    private String suggestion = "情绪状态平稳";
    // 治愈小行动
    private List<String> improvementSuggestions = new ArrayList<>();
    // 风险提示
    private String riskDescription = "当前情绪状态良好，继续保持~";
}
