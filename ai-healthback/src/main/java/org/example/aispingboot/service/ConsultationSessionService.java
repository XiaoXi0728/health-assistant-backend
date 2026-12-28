package org.example.aispingboot.service;

import cn.hutool.core.date.DateUnit;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.aispingboot.DTO.command.ConsulationSessionCreateDTO;
import org.example.aispingboot.DTO.response.ConsultationSessionResponseDTO;
import org.example.aispingboot.entity.ConsultationMessage;
import org.example.aispingboot.entity.ConsultationSession;
import org.example.aispingboot.entity.User;
import org.example.aispingboot.mapper.ConsultationSessionMapper;
import org.example.aispingboot.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
public class ConsultationSessionService {
    @Autowired
    private UserMapper userMapper;

    @Autowired
    private ConsultationSessionMapper consultationSessionMapper;

    @Autowired
    private ConsultationMessageService consultationMessageService;

    // 按ID查询会话，不存在时返回 null
    public ConsultationSession getSessionById(Long sessionId) {
        return consultationSessionMapper.selectById(sessionId);
    }

    // 查询属于指定用户的会话，不存在或不属于该用户时返回 null
    public ConsultationSession getSessionByIdAndUserId(Long sessionId, Long userId) {
        LambdaQueryWrapper<ConsultationSession> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ConsultationSession::getId, sessionId)
                .eq(ConsultationSession::getUserId, userId);
        return consultationSessionMapper.selectOne(queryWrapper);
    }

    // 删除会话及其消息，会话不存在或不属于该用户时返回 false
    @Transactional
    public boolean deleteSession(Long sessionId, Long userId) {
        ConsultationSession session = getSessionByIdAndUserId(sessionId, userId);
        if(session == null) {
            return false;
        }
        consultationMessageService.deleteMessagesBySessionId(sessionId);
        consultationSessionMapper.deleteById(sessionId);
        return true;
    }

    // 更新会话的最近一次情绪分析结果
    public void updateEmotionAnalysis(Long sessionId, String analysisJson) {
        ConsultationSession session = ConsultationSession.builder()
                .id(sessionId)
                .lastEmotionAnalysis(analysisJson)
                .lastEmotionUpdatedAt(LocalDateTime.now())
                .build();
        consultationSessionMapper.updateById(session);
    }

    // 分页查询会话列表（按开始时间倒序，附带最后一条消息与消息数）
    // userId 为 null 时不限制用户（管理端查看全部会话），emotionTag 为空时不做情绪过滤
    public Page<ConsultationSessionResponseDTO> listSessions(Long userId, Integer currentPage, Integer size, String emotionTag) {
        Page<ConsultationSession> page = new Page<>(currentPage, size);
        QueryWrapper<ConsultationSession> queryWrapper = new QueryWrapper<>();
        if(userId != null) {
            queryWrapper.eq("user_id", userId);
        }
        if(StrUtil.isNotBlank(emotionTag)) {
            // 会话最近一次情绪分析的标签 或 会话内某条消息的情绪标签 命中即算
            queryWrapper.apply("(JSON_UNQUOTE(JSON_EXTRACT(last_emotion_analysis, '$.label')) = {0} "
                            + "OR JSON_UNQUOTE(JSON_EXTRACT(last_emotion_analysis, '$.primaryEmotion')) = {0} "
                            + "OR EXISTS (SELECT 1 FROM consultation_message m WHERE m.session_id = consultation_session.id AND m.emotion_tag = {0}))",
                    emotionTag);
        }
        queryWrapper.orderByDesc("started_at").orderByDesc("id");
        consultationSessionMapper.selectPage(page, queryWrapper);

        List<ConsultationSession> sessions = page.getRecords();
        List<Long> sessionIds = new ArrayList<>();
        for (ConsultationSession session : sessions) {
            sessionIds.add(session.getId());
        }
        // 一次查出所有会话的消息，避免逐条查询
        Map<Long, List<ConsultationMessage>> messageMap = sessionIds.isEmpty()
                ? Collections.emptyMap()
                : consultationMessageService.getMessagesGroupBySessionId(sessionIds);

        // 一次查出会话所属用户信息
        Map<Long, User> userMap = getUserMap(sessions);

        List<ConsultationSessionResponseDTO> records = new ArrayList<>();
        for (ConsultationSession session : sessions) {
            ConsultationSessionResponseDTO dto = new ConsultationSessionResponseDTO();
            dto.setId(session.getId());
            dto.setSessionId("session_" + session.getId());
            dto.setUserId(session.getUserId());
            dto.setSessionTitle(session.getSessionTitle());
            dto.setStartedAt(session.getStartedAt());
            dto.setEmotionTag(parseEmotionTag(session.getLastEmotionAnalysis()));

            User user = userMap.get(session.getUserId());
            if(user != null) {
                dto.setUsername(user.getUsername());
                dto.setNickname(user.getNickname());
                // 前端列表头像/标题展示用：昵称优先，没有昵称取用户名
                dto.setUserNickname(StrUtil.isBlank(user.getNickname()) ? user.getUsername() : user.getNickname());
            } else {
                dto.setUserNickname("未知用户");
            }

            List<ConsultationMessage> messages = messageMap.getOrDefault(session.getId(), Collections.emptyList());
            dto.setMessageCount(messages.size());
            dto.setDurationMinutes(0L);
            if (!messages.isEmpty()) {
                ConsultationMessage lastMessage = messages.get(messages.size() - 1);
                dto.setLastMessage(lastMessage.getContent());
                dto.setLastMessageContent(lastMessage.getContent());
                dto.setLastMessageTime(lastMessage.getCreatedAt());
                if(session.getStartedAt() != null && lastMessage.getCreatedAt() != null) {
                    long minutes = java.time.Duration.between(session.getStartedAt(), lastMessage.getCreatedAt()).toMinutes();
                    dto.setDurationMinutes(Math.max(minutes, 0L));
                }
            }
            records.add(dto);
        }

        Page<ConsultationSessionResponseDTO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(records);
        return result;
    }

    // 批量查询会话所属用户
    private Map<Long, User> getUserMap(List<ConsultationSession> sessions) {
        List<Long> userIds = new ArrayList<>();
        for (ConsultationSession session : sessions) {
            if(session.getUserId() != null && !userIds.contains(session.getUserId())) {
                userIds.add(session.getUserId());
            }
        }
        if(userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, User> userMap = new java.util.HashMap<>();
        for (User user : userMapper.selectBatchIds(userIds)) {
            userMap.put(user.getId(), user);
        }
        return userMap;
    }

    // 从会话的情绪分析JSON中取出情绪标签
    private String parseEmotionTag(String lastEmotionAnalysis) {
        if(StrUtil.isBlank(lastEmotionAnalysis)) {
            return null;
        }
        try {
            cn.hutool.json.JSONObject json = cn.hutool.json.JSONUtil.parseObj(lastEmotionAnalysis);
            String label = json.getStr("label");
            return StrUtil.isNotBlank(label) ? label : json.getStr("primaryEmotion");
        } catch (Exception e) {
            return null;
        }
    }


    public ConsultationSession createSession(Long userId, ConsulationSessionCreateDTO createDTO) {
        // 验证用户是否存在
        User user = userMapper.selectById(userId);
        if(user != null) {
            // 创建会话
            ConsultationSession session = ConsultationSession.builder()
                    .userId(userId)
                    .sessionTitle(createDTO.getSessionTitle())
                    .startedAt(LocalDateTime.now())
                    .build();
            // 没有标题，默认标题为会话ID
            if(StrUtil.isBlank(createDTO.getSessionTitle())) {
                session.setSessionTitle(String.format("小度顾问 - %s", DateUtil.format(LocalDateTime.now(), "MM-dd HH:mm:ss")));
            }

            // 保存会话
            consultationSessionMapper.insert(session);
            return session;
        }
        return null;
    }
}
