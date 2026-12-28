package org.example.aispingboot.DTO.command;

import lombok.Data;

/**
 * 情绪日记提交请求体（JSON 提交）
 */
@Data
public class EmotionDiarySaveDTO {
    // 记录日期 yyyy-MM-dd
    private String diaryDate;

    // 情绪评分 1-10
    private Integer moodScore;

    // 主要情绪
    private String dominantEmotion;

    // 情绪触发因素
    private String emotionTriggers;

    // 日记内容
    private String diaryContent;

    // 睡眠质量 1-5
    private Integer sleepQuality;

    // 压力水平 1-5
    private Integer stressLevel;
}
