package org.example.aispingboot.DTO.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话列表项（前台会话列表、后台咨询记录共用）
 */
@Data
public class ConsultationSessionResponseDTO {
    private Long id;
    private Long userId;
    // 用户昵称（后台咨询记录列表展示）
    private String userNickname;
    private String sessionTitle;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startedAt;

    // 会话持续时长（分钟）
    private Long durationMinutes;
    // 消息条数
    private Long messageCount;
    // 最后一条消息内容
    private String lastMessageContent;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastMessageTime;
}
