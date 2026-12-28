package org.example.aispingboot.DTO.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 综合数据分析概览（结构与前端 dashboard.vue 一致）
 */
@Data
public class DataOverviewResponseDTO {
    // 系统概览
    private SystemOverview systemOverview = new SystemOverview();

    // 情绪趋势（近7天）
    private List<EmotionTrendItem> emotionTrend = new ArrayList<>();

    // 咨询会话统计
    private ConsultationStats consultationStats = new ConsultationStats();

    // 用户活跃度趋势（近7天）
    private List<UserActivityItem> userActivity = new ArrayList<>();

    @Data
    public static class SystemOverview {
        // 总用户数
        private Long totalUsers = 0L;

        // 活跃用户数（状态正常的用户）
        private Long activeUsers = 0L;

        // 情绪日记总数
        private Long totalDiaries = 0L;

        // 今日新增情绪日记
        private Long todayNewDiaries = 0L;

        // 咨询会话总数
        private Long totalSessions = 0L;

        // 今日新增咨询会话
        private Long todayNewSessions = 0L;

        // 平均情绪评分
        private Double avgMoodScore = 0.0;
    }

    @Data
    public static class EmotionTrendItem {
        // 日期 MM-dd
        private String date;

        // 平均情绪评分
        private Double avgMoodScore = 0.0;

        // 记录数量
        private Long recordCount = 0L;

        public EmotionTrendItem(String date, Double avgMoodScore, Long recordCount) {
            this.date = date;
            this.avgMoodScore = avgMoodScore;
            this.recordCount = recordCount;
        }
    }

    @Data
    public static class ConsultationStats {
        // 总会话数
        private Long totalSessions = 0L;

        // 平均时长（分钟）
        private Double avgDurationMinutes = 0.0;

        // 每日咨询趋势
        private List<DailyConsultationItem> dailyTrend = new ArrayList<>();
    }

    @Data
    public static class DailyConsultationItem {
        // 日期 MM-dd
        private String date;

        // 会话数量
        private Long sessionCount = 0L;

        // 参与用户数
        private Long userCount = 0L;

        public DailyConsultationItem(String date, Long sessionCount, Long userCount) {
            this.date = date;
            this.sessionCount = sessionCount;
            this.userCount = userCount;
        }
    }

    @Data
    public static class UserActivityItem {
        // 日期 MM-dd
        private String date;

        // 活跃用户（当天有会话或写日记的用户）
        private Long activeUsers = 0L;

        // 新增用户
        private Long newUsers = 0L;

        // 写日记的用户
        private Long diaryUsers = 0L;

        // 发起咨询的用户
        private Long consultationUsers = 0L;

        public UserActivityItem(String date, Long activeUsers, Long newUsers, Long diaryUsers, Long consultationUsers) {
            this.date = date;
            this.activeUsers = activeUsers;
            this.newUsers = newUsers;
            this.diaryUsers = diaryUsers;
            this.consultationUsers = consultationUsers;
        }
    }
}
