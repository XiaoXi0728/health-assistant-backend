package org.example.aispingboot.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
import org.example.aispingboot.AIService.PsychologicalSupportService;
import org.example.aispingboot.AIService.StructOutPute;
import org.example.aispingboot.DTO.command.ConsulationSessionCreateDTO;
import org.example.aispingboot.DTO.command.ConsultationStreamDTO;
import org.example.aispingboot.DTO.response.ConsultationMessageResponseDTO;
import org.example.aispingboot.DTO.response.ConsultationSessionResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.entity.ConsultationSession;
import org.example.aispingboot.service.ConsultationMessageService;
import org.example.aispingboot.service.ConsultationSessionService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.result.view.Fragment;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/psychological-chat")
public class PsychologicalChat {
    @Autowired
    private PsychologicalSupportService psychologicalSupportService;

    @Autowired
    private ConsultationSessionService consultationSessionService;

    @Autowired
    private ConsultationMessageService consultationMessageService;

    // 分页查询会话列表
    // 普通用户只查自己的会话，管理员(roleType=2)查全部会话
    @GetMapping("/sessions")
    public Result<Page<ConsultationSessionResponseDTO>> listSessions(
            @RequestParam(value = "currentPage", required = false) Integer currentPage,
            @RequestParam(value = "size", required = false) Integer size,
            @RequestParam(value = "pageNum", required = false) Integer pageNum,
            @RequestParam(value = "pageSize", required = false) Integer pageSize,
            @RequestParam(value = "emotionTag", required = false) String emotionTag) {
        Integer page = currentPage != null ? currentPage : (pageNum != null ? pageNum : 1);
        Integer pageSizeValue = size != null ? size : (pageSize != null ? pageSize : 10);
        DecodedJWT jwt = JwtTokenUtil.verifyToken(JwtTokenUtil.getCurrentToken());
        Long userId = jwt.getClaim("userId").asLong();
        Integer roleType = jwt.getClaim("roleType").asInt();
        // 管理员查看全部用户会话
        Long queryUserId = Integer.valueOf(2).equals(roleType) ? null : userId;
        Page<ConsultationSessionResponseDTO> result = consultationSessionService.listSessions(queryUserId, page, pageSizeValue, emotionTag);
        return Result.ok(result);
    }

    // 查询指定会话的消息列表（管理员可查看任意用户的会话）
    @GetMapping("/sessions/{sessionId}/messages")
    public Result<List<ConsultationMessageResponseDTO>> listMessages(@PathVariable("sessionId") String sessionId) {
        Long dbSessionId = parseSessionId(sessionId);
        if(dbSessionId == null) {
            return Result.ok(Collections.emptyList());
        }
        boolean isAdmin = Integer.valueOf(2).equals(getCurrentRoleType());
        if(isAdmin) {
            // 管理员不校验会话归属
            if(consultationSessionService.getSessionById(dbSessionId) == null) {
                return Result.ok(Collections.emptyList());
            }
        } else {
            Long userId = getCurrentUserId();
            // 会话不存在或不属于当前用户时返回空列表
            if(consultationSessionService.getSessionByIdAndUserId(dbSessionId, userId) == null) {
                return Result.ok(Collections.emptyList());
            }
        }
        return Result.ok(consultationMessageService.getMessagesBySessionId(dbSessionId));
    }

    // 删除指定会话（连同会话消息）
    @DeleteMapping("/sessions/{sessionId}")
    public Result<Void> deleteSession(@PathVariable("sessionId") String sessionId) {
        Long userId = getCurrentUserId();
        Long dbSessionId = parseSessionId(sessionId);
        if(dbSessionId == null || !consultationSessionService.deleteSession(dbSessionId, userId)) {
            return Result.error(ResultCode.BUSINESS_ERROR.getCode(), "会话不存在或无权操作", null);
        }
        return Result.ok();
    }

    // 获取指定会话的情绪分析结果（无分析结果时返回默认情绪对象，避免前端拿到 null）
    @GetMapping("/session/{sessionId}/emotion")
    public Result<Map<String, Object>> getSessionEmotion(@PathVariable("sessionId") String sessionId) {
        Long userId = getCurrentUserId();
        Long dbSessionId = parseSessionId(sessionId);
        ConsultationSession session = dbSessionId == null ? null
                : consultationSessionService.getSessionByIdAndUserId(dbSessionId, userId);
        Map<String, Object> emotion = defaultEmotion();
        if(session != null && StrUtil.isNotBlank(session.getLastEmotionAnalysis())) {
            try {
                emotion.putAll(JSONUtil.parseObj(session.getLastEmotionAnalysis()));
            } catch (Exception e) {
                // 分析结果格式异常时返回默认情绪
            }
        }
        return Result.ok(emotion);
    }

    // 默认情绪数据（与前端情绪花园所需字段保持一致）
    private Map<String, Object> defaultEmotion() {
        Map<String, Object> emotion = new LinkedHashMap<>();
        emotion.put("primaryEmotion", "中性");
        emotion.put("emotionScore", 50);
        emotion.put("isNegative", false);
        emotion.put("riskLevel", 0);
        emotion.put("suggestion", "情绪状态平稳");
        emotion.put("improvementSuggestions", Collections.emptyList());
        emotion.put("riskDescription", "");
        return emotion;
    }

    @PostMapping("/session/start")
    public Result<StructOutPute.StreamChatSession> startSession(@Valid @RequestBody ConsulationSessionCreateDTO createDTO) {
        // 获取当前用户
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
        Long userId = jwt.getClaim("userId").asLong();
        StructOutPute.StreamChatSession session = psychologicalSupportService.startSession(userId, createDTO);
        return Result.ok(session);
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)  // "text/event-stream"
    public Flux<ServerSentEvent<String>> streamChat(@Valid @RequestBody ConsultationStreamDTO streamDTO) {
        // 获取当前用户
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
        Long userId = jwt.getClaim("userId").asLong();

        if(userId == null) {
            return Flux.just(ServerSentEvent.<String>builder()
                    .event("error")
                    .data(JSONUtil.toJsonStr(Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), "用户未登录")))
                    .build());
        }

        // 开始流式对话
        return psychologicalSupportService.streamPsychologicalChat(streamDTO.getSessionId(), streamDTO.getUserMessage())
                .map(Fragment -> {
                    return ServerSentEvent.<String>builder()
                        .event("message")
                        .data(JSONUtil.toJsonStr(Result.ok(Map.of("content", Fragment, "type", "normal"))))
                        .build();
                })
                .concatWith(Flux.just(ServerSentEvent.<String>builder()
                        .event("done")
                        .data("{}")
                        .build()
                ))
                .delayElements(Duration.ofMillis(50));  // 添加延迟，模拟真实对话延迟
    }

    // 从当前请求的token中解析用户ID
    private Long getCurrentUserId() {
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
        return jwt.getClaim("userId").asLong();
    }

    // 从当前请求的token中解析角色类型
    private Integer getCurrentRoleType() {
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
        return jwt.getClaim("roleType").asInt();
    }

    // 解析前端传入的会话ID，兼容 session_12 与 12 两种写法
    private Long parseSessionId(String sessionId) {
        if(sessionId == null) {
            return null;
        }
        String idStr = sessionId.startsWith("session_") ? sessionId.substring("session_".length()) : sessionId;
        try {
            return Long.parseLong(idStr);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
