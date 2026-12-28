package org.example.aispingboot.AIService;

public class StructOutPute {
    public record StreamChatSession(
            String sessionId,
            Long userHash,
            String initialMessage,
            Long startTime,
            Long expireTime,
            Integer messageCount,
            String status
    ) {}
}
