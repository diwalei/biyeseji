package org.example.aispingboot.DTO.command;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 保存一次心理测评记录
 * <p>
 * 题目、选项分值与分档规则都在前端（src/data/psychTests.js），
 * 前端算好分数后把结果提交上来，后端只负责落库。
 */
@Data
public class PsychTestRecordSaveDTO {

    // 量表编码，如 phq9 / gad7
    @NotBlank(message = "量表编码不能为空")
    private String testCode;

    // 量表名称（存快照，日后题库改名不影响历史记录）
    private String testName;

    private Integer totalScore;

    private Integer maxScore;

    // 等级编码，如 normal / mild / moderate / severe
    private String level;

    // 等级文案，如「轻度抑郁」
    private String levelText;

    // 是否触发风险提示，1 是 0 否
    private Integer riskFlag;

    // 每题选中的分值
    private List<Integer> answers;
}
