package org.example.aispingboot.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 心理测试作答记录
 */
@Data
@TableName("psych_test_record")
public class PsychTestRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("user_id")
    private Long userId;

    // 量表编码，如 phq9 / gad7
    @TableField("test_code")
    private String testCode;

    @TableField("test_name")
    private String testName;

    // 总分
    @TableField("total_score")
    private Integer totalScore;

    // 满分，便于前端算百分比
    @TableField("max_score")
    private Integer maxScore;

    // 等级编码，如 normal/mild/moderate
    private String level;

    // 等级文案，如"轻度抑郁"
    @TableField("level_text")
    private String levelText;

    // 是否触发风险提示（如 PHQ-9 第 9 题有自杀意念）
    @TableField("risk_flag")
    private Integer riskFlag;

    // 每道题的作答，JSON 数组
    private String answers;

    @TableField("created_at")
    private LocalDateTime createdAt;
}
