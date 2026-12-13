package org.example.aispingboot.DTO.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 后台数据看板返回对象
 */
@Data
public class DataAnalyticsResponseDTO {

    private SystemOverviewDTO systemOverview = new SystemOverviewDTO();
    private List<EmotionTrendDTO> emotionTrend = new ArrayList<>();
    private ConsultationStatsDTO consultationStats = new ConsultationStatsDTO();
    private List<UserActivityDTO> userActivity = new ArrayList<>();

    /**
     * 顶部四个指标卡
     */
    @Data
    public static class SystemOverviewDTO {
        private Integer totalUsers;
        private Integer activeUsers;
        private Integer totalDiaries;
        private Integer totalSessions;
        private Double avgMoodScore;
        private Long todayNewUsers;
        private Long todayNewDiaries;
        private Long todayNewSessions;
    }

    /**
     * 情绪趋势（近7天）
     */
    @Data
    public static class EmotionTrendDTO {
        private String date;
        private Double avgMoodScore;
        private Integer recordCount;
    }

    /**
     * 咨询会话统计
     */
    @Data
    public static class ConsultationStatsDTO {
        private Integer totalSessions;
        private Long avgDurationMinutes;
        private List<DailySessionDTO> dailyTrend = new ArrayList<>();
    }

    /**
     * 每日会话量
     */
    @Data
    public static class DailySessionDTO {
        private String date;
        private Integer sessionCount;
        private Long userCount;
    }

    /**
     * 用户活跃度趋势
     */
    @Data
    public static class UserActivityDTO {
        private String date;
        private Integer activeUsers;
        private Long newUsers;
        private Integer diaryUsers;
        private Integer consultationUsers;
    }
}
