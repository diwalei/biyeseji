package org.example.aispingboot.DTO.query;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 情绪日记查询参数
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class EmotionDiaryQueryDTO extends PageQueryDTO {

    // 月份筛选，形如 2026-11（"我的日记"用）
    private String month;

    // 用户ID（后台列表用）
    private Long userId;

    // 情绪评分区间，形如 1-3（后台列表用）
    private String moodScreRange;
}
