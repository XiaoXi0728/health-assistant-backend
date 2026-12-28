package org.example.aispingboot.DTO.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话列表响应
 */
@Data
public class ConsultationSessionResponseDTO {
    // 会话ID（数据库主键）
    private Long id;

    // 会话ID（前端使用，格式 session_主键）
    private String sessionId;

    // 用户ID
    private Long userId;

    // 用户名
    private String username;

    // 用户昵称
    private String nickname;

    // 用户显示名（昵称优先，没有昵称时用用户名）
    private String userNickname;

    // 情绪标签（取会话最近一次情绪分析结果）
    private String emotionTag;

    // 会话标题
    private String sessionTitle;

    // 开始时间
    private LocalDateTime startedAt;

    // 最后一条消息内容
    private String lastMessage;

    // 最后一条消息内容（前端列表展示字段）
    private String lastMessageContent;

    // 最后一条消息时间
    private LocalDateTime lastMessageTime;

    // 消息数量
    private Integer messageCount;

    // 会话时长（分钟）
    private Long durationMinutes;
}
