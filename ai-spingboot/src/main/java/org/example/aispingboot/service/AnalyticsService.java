package org.example.aispingboot.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.example.aispingboot.DTO.response.DataAnalyticsResponseDTO;
import org.example.aispingboot.entity.ConsultationMessage;
import org.example.aispingboot.entity.ConsultationSession;
import org.example.aispingboot.entity.EmotionDiary;
import org.example.aispingboot.entity.User;
import org.example.aispingboot.mapper.ConsultationMessageMapper;
import org.example.aispingboot.mapper.ConsultationSessionMapper;
import org.example.aispingboot.mapper.EmotionDiaryMapper;
import org.example.aispingboot.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 后台数据看板统计
 */
@Service
public class AnalyticsService {

    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("MM-dd");

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private ConsultationSessionMapper sessionMapper;

    @Autowired
    private ConsultationMessageMapper messageMapper;

    @Autowired
    private EmotionDiaryMapper emotionDiaryMapper;

    public DataAnalyticsResponseDTO overview() {
        LocalDate today = LocalDate.now();

        List<User> users = userMapper.selectList(null);
        List<EmotionDiary> diaries = emotionDiaryMapper.selectList(null);
        List<ConsultationSession> sessions = sessionMapper.selectList(null);

        DataAnalyticsResponseDTO result = new DataAnalyticsResponseDTO();
        result.setSystemOverview(systemOverview(users, diaries, sessions, today));
        result.setEmotionTrend(emotionTrend(diaries, today));
        result.setConsultationStats(consultationStats(sessions, today));
        result.setUserActivity(userActivity(users, diaries, sessions, today));
        return result;
    }

    private DataAnalyticsResponseDTO.SystemOverviewDTO systemOverview(List<User> users, List<EmotionDiary> diaries,
                                                                     List<ConsultationSession> sessions, LocalDate today) {
        DataAnalyticsResponseDTO.SystemOverviewDTO overview = new DataAnalyticsResponseDTO.SystemOverviewDTO();
        overview.setTotalUsers(users.size());
        overview.setTotalDiaries(diaries.size());
        overview.setTotalSessions(sessions.size());

        // 近7天有咨询或写日记的用户算活跃
        Set<Long> activeUserIds = new HashSet<>();
        LocalDateTime weekAgo = today.minusDays(7).atStartOfDay();
        sessions.stream()
                .filter(s -> s.getStartedAt() != null && s.getStartedAt().isAfter(weekAgo))
                .forEach(s -> activeUserIds.add(s.getUserId()));
        diaries.stream()
                .filter(d -> d.getDiaryDate() != null && d.getDiaryDate().isAfter(today.minusDays(7)))
                .forEach(d -> activeUserIds.add(d.getUserId()));
        overview.setActiveUsers(activeUserIds.size());

        // 平均情绪评分，保留一位小数
        double avgMood = diaries.stream()
                .filter(d -> d.getMoodScore() != null)
                .mapToInt(EmotionDiary::getMoodScore)
                .average()
                .orElse(0);
        overview.setAvgMoodScore(Math.round(avgMood * 10) / 10.0);

        overview.setTodayNewUsers(users.stream()
                .filter(u -> u.getCreatedAt() != null && u.getCreatedAt().toLocalDate().equals(today))
                .count());
        overview.setTodayNewDiaries(diaries.stream()
                .filter(d -> today.equals(d.getDiaryDate()))
                .count());
        overview.setTodayNewSessions(sessions.stream()
                .filter(s -> s.getStartedAt() != null && s.getStartedAt().toLocalDate().equals(today))
                .count());
        return overview;
    }

    private List<DataAnalyticsResponseDTO.EmotionTrendDTO> emotionTrend(List<EmotionDiary> diaries, LocalDate today) {
        List<DataAnalyticsResponseDTO.EmotionTrendDTO> trend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            List<EmotionDiary> dayDiaries = diaries.stream()
                    .filter(d -> day.equals(d.getDiaryDate()))
                    .toList();
            double avg = dayDiaries.stream()
                    .filter(d -> d.getMoodScore() != null)
                    .mapToInt(EmotionDiary::getMoodScore)
                    .average()
                    .orElse(0);

            DataAnalyticsResponseDTO.EmotionTrendDTO item = new DataAnalyticsResponseDTO.EmotionTrendDTO();
            item.setDate(day.format(DAY_FORMAT));
            item.setAvgMoodScore(Math.round(avg * 10) / 10.0);
            item.setRecordCount(dayDiaries.size());
            trend.add(item);
        }
        return trend;
    }

    private DataAnalyticsResponseDTO.ConsultationStatsDTO consultationStats(List<ConsultationSession> sessions, LocalDate today) {
        DataAnalyticsResponseDTO.ConsultationStatsDTO stats = new DataAnalyticsResponseDTO.ConsultationStatsDTO();
        stats.setTotalSessions(sessions.size());

        // 平均会话时长：最后一条消息时间 - 开始时间，只统计最近30天
        LocalDateTime monthAgo = today.minusDays(30).atStartOfDay();
        List<ConsultationSession> recent = sessions.stream()
                .filter(s -> s.getStartedAt() != null && s.getStartedAt().isAfter(monthAgo))
                .toList();

        long totalMinutes = 0;
        int counted = 0;
        for (ConsultationSession session : recent) {
            List<ConsultationMessage> messages = messageMapper.selectList(
                    new LambdaQueryWrapper<ConsultationMessage>()
                            .eq(ConsultationMessage::getSessionId, session.getId())
                            .orderByDesc(ConsultationMessage::getCreatedAt)
                            .last("limit 1"));
            if (!messages.isEmpty() && messages.get(0).getCreatedAt() != null) {
                totalMinutes += Math.max(0,
                        Duration.between(session.getStartedAt(), messages.get(0).getCreatedAt()).toMinutes());
                counted++;
            }
        }
        stats.setAvgDurationMinutes(counted == 0 ? 0L : Math.round((double) totalMinutes / counted));

        List<DataAnalyticsResponseDTO.DailySessionDTO> dailyTrend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            List<ConsultationSession> daySessions = sessions.stream()
                    .filter(s -> s.getStartedAt() != null && s.getStartedAt().toLocalDate().equals(day))
                    .toList();

            DataAnalyticsResponseDTO.DailySessionDTO item = new DataAnalyticsResponseDTO.DailySessionDTO();
            item.setDate(day.format(DAY_FORMAT));
            item.setSessionCount(daySessions.size());
            item.setUserCount(daySessions.stream().map(ConsultationSession::getUserId).distinct().count());
            dailyTrend.add(item);
        }
        stats.setDailyTrend(dailyTrend);
        return stats;
    }

    private List<DataAnalyticsResponseDTO.UserActivityDTO> userActivity(List<User> users, List<EmotionDiary> diaries,
                                                                       List<ConsultationSession> sessions, LocalDate today) {
        List<DataAnalyticsResponseDTO.UserActivityDTO> activity = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);

            List<Long> diaryUsers = diaries.stream()
                    .filter(d -> day.equals(d.getDiaryDate()))
                    .map(EmotionDiary::getUserId)
                    .distinct()
                    .toList();
            List<Long> sessionUsers = sessions.stream()
                    .filter(s -> s.getStartedAt() != null && s.getStartedAt().toLocalDate().equals(day))
                    .map(ConsultationSession::getUserId)
                    .distinct()
                    .toList();

            Set<Long> active = new HashSet<>(diaryUsers);
            active.addAll(sessionUsers);

            DataAnalyticsResponseDTO.UserActivityDTO item = new DataAnalyticsResponseDTO.UserActivityDTO();
            item.setDate(day.format(DAY_FORMAT));
            item.setActiveUsers(active.size());
            item.setNewUsers(users.stream()
                    .filter(u -> u.getCreatedAt() != null && u.getCreatedAt().toLocalDate().equals(day))
                    .count());
            item.setDiaryUsers(diaryUsers.size());
            item.setConsultationUsers(sessionUsers.size());
            activity.add(item);
        }
        return activity;
    }
}
