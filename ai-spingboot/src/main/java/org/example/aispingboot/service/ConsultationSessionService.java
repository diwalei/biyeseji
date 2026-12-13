package org.example.aispingboot.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.aispingboot.DTO.command.ConsultationSessionCreateDTO;
import org.example.aispingboot.DTO.response.ConsultationMessageResponseDTO;
import org.example.aispingboot.DTO.response.EmotionAnalysisDTO;
import org.example.aispingboot.DTO.response.ConsultationSessionResponseDTO;
import org.example.aispingboot.entity.ConsultationMessage;
import org.example.aispingboot.entity.ConsultationSession;
import org.example.aispingboot.entity.User;
import org.example.aispingboot.mapper.ConsultationMessageMapper;
import org.example.aispingboot.mapper.ConsultationSessionMapper;
import org.example.aispingboot.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ConsultationSessionService {
    @Autowired
    private UserMapper userMapper;

    @Autowired
    private ConsultationSessionMapper consultationSessionMapper;

    @Autowired
    private ConsultationMessageMapper consultationMessageMapper;

    public ConsultationSession createSession(Long userId, ConsultationSessionCreateDTO createDTO) {
        // 验证用户是否存在
        User user = userMapper.selectById(userId);
        if (user != null) {
            // 创建会话记录,通过builder转换
            ConsultationSession session = ConsultationSession.builder()
                    .userId(userId)
                    .sessionTitle(createDTO.getSessionTitle())
                    .startedAt(LocalDateTime.now())
                    .build();
            // 如果未提供标题 ，hutool插件判断当前内容是否存在
            if (StrUtil.isBlank(createDTO.getSessionTitle())) {
                session.setSessionTitle(String.format("心理AI助手 - " + DateUtil.format(LocalDateTime.now(), "MM-dd HH:mm")));
            }

            // 插入记录
            consultationSessionMapper.insert(session);
            return session;
        }

        return null;
    }

    /**
     * 会话分页列表。userId 为 null 时查全部（后台用），否则只查该用户（前台用）。
     *
     * 分页三要素：
     *   current：第几页（从 1 开始）
     *   size   ：每页几条
     *   total  ：总条数（由分页插件自动执行 COUNT 得到）
     */
    public Page<ConsultationSessionResponseDTO> pageSessions(long current, long size, Long userId) {
        // ① 拼查询条件
        LambdaQueryWrapper<ConsultationSession> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            // 只查某个用户的会话，对应 SQL：WHERE user_id = ?
            wrapper.eq(ConsultationSession::getUserId, userId);
        }
        // 排序：最近开始的会话排前面；开始时间相同再按 id 倒序，保证顺序稳定
        wrapper.orderByDesc(ConsultationSession::getStartedAt).orderByDesc(ConsultationSession::getId);

        // ② 执行分页查询（真分页，依赖 MybatisPlusConfig 里注册的分页插件）
        //    插件会自动做两件事：
        //      SELECT COUNT(*) ...                       → 结果写入 page.total
        //      SELECT ... ORDER BY ... LIMIT offset, size → 结果写入 page.records
        //    其中 offset = (current - 1) * size
        Page<ConsultationSession> page = consultationSessionMapper.selectPage(new Page<>(current, size), wrapper);

        // ③ 批量取这些会话所属用户的昵称
        //    先收集这 10 条会话涉及的 userId（去重），再一次性查回来，避免每条会话都查一次用户（N+1 问题）
        List<Long> userIds = page.getRecords().stream()
                .map(ConsultationSession::getUserId)   // 每条会话 → 它的 userId
                .distinct()                            // 去重（同一用户可能有多条会话）
                .collect(Collectors.toList());
        // 构造 userId → User 的映射表，方便下面按 id 取用户信息，避免多次查询
        Map<Long, User> userMap = userIds.isEmpty()
                ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()          // 一次 SELECT ... WHERE id IN (...)
                        .collect(Collectors.toMap(User::getId, Function.identity()));

        // ④ 实体 → 返回给前端的 DTO， 主要是调用 tosessionDTO补上昵称、消息数等前端需要的字段）转换成stream才可以用map转换，自动传入不需要写循环
        List<ConsultationSessionResponseDTO> records = page.getRecords().stream()
                .map(session -> toSessionDTO(session, userMap.get(session.getUserId())))
                .collect(Collectors.toList());

        // ⑤ 组装新的 Page：为了返回前端之前的page是从数据库中查出来的
        //    保留 current / size / total 三个分页信息，只把 records 换成 DTO 列表
        //    这样前端既知道"这一页有哪些会话"，也知道"总共多少条、共几页"
        Page<ConsultationSessionResponseDTO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(records);
        return result;
    }

    /**
     * 会话内的消息列表（按时间正序）
     */
    public List<ConsultationMessageResponseDTO> listMessages(Long sessionId) {
        List<ConsultationMessage> messages = consultationMessageMapper.selectList(
                new LambdaQueryWrapper<ConsultationMessage>()
                        .eq(ConsultationMessage::getSessionId, sessionId)
                        .orderByAsc(ConsultationMessage::getCreatedAt)
                        .orderByAsc(ConsultationMessage::getId));

        return messages.stream().map(this::toMessageDTO).collect(Collectors.toList());
    }

    /**
     * 删除会话（消息会随外键级联删除）
     */
    public boolean deleteSession(Long sessionId) {
        return consultationSessionMapper.deleteById(sessionId) > 0;
    }

    /**
     * 查询会话归属用户，用于权限校验
     */
    public Long findOwnerId(Long sessionId) {
        ConsultationSession session = consultationSessionMapper.selectById(sessionId);
        return session == null ? null : session.getUserId();
    }

    public boolean exists(Long sessionId) {
        return consultationSessionMapper.selectById(sessionId) != null;
    }

    /**
     * 情绪花园数据：优先取会话上存的 AI 分析结果，没有就返回中性默认值
     */
    public EmotionAnalysisDTO getEmotion(Long sessionId) {
        ConsultationSession session = consultationSessionMapper.selectById(sessionId);
        EmotionAnalysisDTO dto = new EmotionAnalysisDTO();
        if (session == null || StrUtil.isBlank(session.getLastEmotionAnalysis())) {
            return dto;
        }
        try {
            JSONObject json = JSONUtil.parseObj(session.getLastEmotionAnalysis());
            if (json.containsKey("primaryEmotion")) {
                dto.setPrimaryEmotion(json.getStr("primaryEmotion"));
            }
            if (json.containsKey("emotionScore")) {
                dto.setEmotionScore(json.getInt("emotionScore"));
            }
            if (json.containsKey("isNegative")) {
                dto.setIsNegative(json.getBool("isNegative"));
            }
            if (json.containsKey("riskLevel")) {
                dto.setRiskLevel(json.getInt("riskLevel"));
            }
            if (json.containsKey("suggestion")) {
                dto.setSuggestion(json.getStr("suggestion"));
            }
            if (json.containsKey("riskDescription")) {
                dto.setRiskDescription(json.getStr("riskDescription"));
            }
            if (json.containsKey("improvementSuggestions")) {
                dto.setImprovementSuggestions(json.getBeanList("improvementSuggestions", String.class));
            }
        } catch (Exception e) {
            // 历史数据格式不对就当没有分析结果，别让接口整体失败
            return new EmotionAnalysisDTO();
        }
        return dto;
    }

    private ConsultationSessionResponseDTO toSessionDTO(ConsultationSession session, User user) {
        ConsultationSessionResponseDTO dto = new ConsultationSessionResponseDTO();
        dto.setId(session.getId());
        dto.setUserId(session.getUserId());
        dto.setSessionTitle(session.getSessionTitle());
        dto.setStartedAt(session.getStartedAt());
        if (user != null) {
            dto.setUserNickname(user.getDisplayName());
        }

        // 统计消息条数和最后一条消息
        List<ConsultationMessage> messages = consultationMessageMapper.selectList(
                new LambdaQueryWrapper<ConsultationMessage>()
                        .eq(ConsultationMessage::getSessionId, session.getId())
                        .orderByAsc(ConsultationMessage::getCreatedAt));

        dto.setMessageCount((long) messages.size());
        if (!messages.isEmpty()) {
            ConsultationMessage last = messages.get(messages.size() - 1);
            String content = last.getContent();
            dto.setLastMessageContent(content != null && content.length() > 60
                    ? content.substring(0, 60) + "..."
                    : content);
            dto.setLastMessageTime(last.getCreatedAt());
        }

        LocalDateTime end = dto.getLastMessageTime() != null ? dto.getLastMessageTime() : session.getStartedAt();
        if (session.getStartedAt() != null && end != null) {
            dto.setDurationMinutes(Math.max(0, Duration.between(session.getStartedAt(), end).toMinutes()));
        } else {
            dto.setDurationMinutes(0L);
        }
        return dto;
    }

    private ConsultationMessageResponseDTO toMessageDTO(ConsultationMessage message) {
        ConsultationMessageResponseDTO dto = new ConsultationMessageResponseDTO();
        dto.setId(message.getId());
        dto.setSessionId(message.getSessionId());
        dto.setSenderType(message.getSenderType());
        dto.setMessageType(message.getMessageType());
        dto.setContent(message.getContent());
        dto.setEmotionTag(message.getEmotionTag());
        dto.setAiModel(message.getAiModel());
        dto.setCreatedAt(message.getCreatedAt());
        dto.setSenderTypeDesc(message.getSenderTypeDesc());
        dto.setMessageTypeDesc(message.getMessageTypeDesc());
        dto.calculateContentLength();
        return dto;
    }
}
