package org.example.aispingboot.AIService;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.example.aispingboot.service.ConsultationSessionService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
public class EmotionAnalysisService {
    @Autowired
    @Qualifier("emotion-ai")
    private ChatClient chatClient;

    @Autowired
    private ConsultationSessionService consultationSessionService;

    // 情绪分析使用的模型
    @Value("${emotion.analysis.model:Qwen/Qwen2.5-7B-Instruct}")
    private String model;

    // 异步分析用户消息的情绪，结果写入会话的最近一次情绪分析
    public CompletableFuture<Void> analyzeAsync(Long sessionId, String userMessage) {
        return CompletableFuture.runAsync(() -> {
            try {
                Map<String, Object> analysis = analyze(userMessage);
                consultationSessionService.updateEmotionAnalysis(sessionId, JSONUtil.toJsonStr(analysis));
            } catch (Exception e) {
                // 情绪分析失败不影响正常对话，保留上一次分析结果
            }
        });
    }

    // 调用大模型分析单条用户消息的情绪，返回结构化结果
    public Map<String, Object> analyze(String userMessage) {
        String content = chatClient.prompt()
                .options(OpenAiChatOptions.builder()
                        .model(model)
                        .temperature(0.2)
                        .build())
                .system(PromptManage.EMOTION_ANALYSIS_SYSTEM_PROMPT)
                .user(userMessage)
                .call()
                .content();
        return normalize(content);
    }

    // 把模型返回的文本解析并补全成前端需要的固定结构
    private Map<String, Object> normalize(String content) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("primaryEmotion", "中性");
        result.put("label", "中性");
        result.put("emotionScore", 50);
        result.put("isNegative", false);
        result.put("riskLevel", 0);
        result.put("suggestion", "情绪状态平稳");
        result.put("improvementSuggestions", new ArrayList<String>());
        result.put("riskDescription", "");

        String json = extractJson(content);
        if(StrUtil.isBlank(json)) {
            return result;
        }
        JSONObject obj;
        try {
            obj = JSONUtil.parseObj(json);
        } catch (Exception e) {
            return result;
        }

        String primaryEmotion = obj.getStr("primaryEmotion");
        if(StrUtil.isBlank(primaryEmotion)) {
            primaryEmotion = obj.getStr("label");
        }
        if(StrUtil.isNotBlank(primaryEmotion)) {
            result.put("primaryEmotion", primaryEmotion.trim());
            result.put("label", primaryEmotion.trim());
        }

        Integer score = toInt(obj.get("emotionScore"));
        if(score != null) {
            result.put("emotionScore", Math.max(0, Math.min(100, score)));
        }

        Object negative = obj.get("isNegative");
        if(negative != null) {
            result.put("isNegative", toBoolean(negative));
        }

        Integer riskLevel = toInt(obj.get("riskLevel"));
        if(riskLevel != null) {
            result.put("riskLevel", Math.max(0, Math.min(3, riskLevel)));
        }

        String suggestion = obj.getStr("suggestion");
        if(StrUtil.isNotBlank(suggestion)) {
            result.put("suggestion", suggestion.trim());
        }

        Object suggestions = obj.get("improvementSuggestions");
        if(suggestions instanceof JSONArray array) {
            List<String> list = new ArrayList<>();
            for(Object item : array) {
                if(item != null && StrUtil.isNotBlank(item.toString())) {
                    list.add(item.toString().trim());
                }
            }
            result.put("improvementSuggestions", list);
        }

        String riskDescription = obj.getStr("riskDescription");
        if(StrUtil.isNotBlank(riskDescription)) {
            result.put("riskDescription", riskDescription.trim());
        }
        return result;
    }

    // 从模型输出中截取第一个 { 到最后一个 } 之间的 JSON 文本
    private String extractJson(String content) {
        if(StrUtil.isBlank(content)) {
            return null;
        }
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if(start < 0 || end <= start) {
            return null;
        }
        return content.substring(start, end + 1);
    }

    private Integer toInt(Object value) {
        if(value == null) {
            return null;
        }
        if(value instanceof Number number) {
            return number.intValue();
        }
        try {
            return (int) Double.parseDouble(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private boolean toBoolean(Object value) {
        if(value instanceof Boolean bool) {
            return bool;
        }
        return "true".equalsIgnoreCase(value.toString().trim());
    }
}
