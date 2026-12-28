package org.example.aispingboot.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.example.aispingboot.DTO.response.DataOverviewResponseDTO;
import org.example.aispingboot.entity.ConsultationSession;
import org.example.aispingboot.entity.EmotionDiary;
import org.example.aispingboot.entity.User;
import org.example.aispingboot.mapper.ConsultationMessageMapper;
import org.example.aispingboot.mapper.ConsultationSessionMapper;
import org.example.aispingboot.mapper.EmotionDiaryMapper;
import org.example.aispingboot.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class DataAnalyticsService {
    private static final int TREND_DAYS = 7;
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("MM-dd");

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private ConsultationSessionMapper consultationSessionMapper;

    @Autowired
    private ConsultationMessageMapper consultationMessageMapper;

    @Autowired
    private EmotionDiaryMapper emotionDiaryMapper;

    // 综合数据分析概览
    public DataOverviewResponseDTO getOverview() {
        LocalDate startDate = LocalDate.now().minusDays(TREND_DAYS - 1L);
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();

        DataOverviewResponseDTO dto = new DataOverviewResponseDTO();
        dto.setSystemOverview(buildSystemOverview(todayStart));

        // 近7天的会话与日记数据，供各趋势共用
        List<ConsultationSession> sessions = getSessionsSince(startDate);
        List<EmotionDiary> diaries = getDiariesSince(startDate);

        dto.setEmotionTrend(buildEmotionTrend(startDate, diaries));
        dto.setConsultationStats(buildConsultationStats(sessions, startDate));
        dto.setUserActivity(buildUserActivity(startDate, sessions, diaries));

        return dto;
    }

    // 系统概览
    private DataOverviewResponseDTO.SystemOverview buildSystemOverview(LocalDateTime todayStart) {
        DataOverviewResponseDTO.SystemOverview overview = new DataOverviewResponseDTO.SystemOverview();
        overview.setTotalUsers(userMapper.selectCount(null));
        overview.setActiveUsers(userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getStatus, 1)));
        overview.setTotalDiaries(emotionDiaryMapper.selectCount(null));
        overview.setTodayNewDiaries(emotionDiaryMapper.selectCount(
                new LambdaQueryWrapper<EmotionDiary>().ge(EmotionDiary::getCreatedAt, todayStart)));
        overview.setTotalSessions(consultationSessionMapper.selectCount(null));
        overview.setTodayNewSessions(consultationSessionMapper.selectCount(
                new LambdaQueryWrapper<ConsultationSession>().ge(ConsultationSession::getStartedAt, todayStart)));
        overview.setAvgMoodScore(getAvgMoodScore());
        return overview;
    }

    // 全库平均情绪评分（保留1位小数）
    private Double getAvgMoodScore() {
        QueryWrapper<EmotionDiary> queryWrapper = new QueryWrapper<>();
        queryWrapper.select("AVG(mood_score) AS avg_score");
        List<Map<String, Object>> maps = emotionDiaryMapper.selectMaps(queryWrapper);
        if(maps.isEmpty() || maps.get(0) == null || maps.get(0).get("avg_score") == null) {
            return 0.0;
        }
        return toDouble(maps.get(0).get("avg_score"));
    }

    // 近7天情绪趋势：每日平均评分 + 记录数量
    private List<DataOverviewResponseDTO.EmotionTrendItem> buildEmotionTrend(LocalDate startDate, List<EmotionDiary> diaries) {
        Map<LocalDate, Integer> scoreSum = new HashMap<>();
        Map<LocalDate, Integer> countMap = new HashMap<>();
        for (EmotionDiary diary : diaries) {
            if(diary.getDiaryDate() == null || diary.getMoodScore() == null) {
                continue;
            }
            scoreSum.merge(diary.getDiaryDate(), diary.getMoodScore(), Integer::sum);
            countMap.merge(diary.getDiaryDate(), 1, Integer::sum);
        }

        List<DataOverviewResponseDTO.EmotionTrendItem> items = new ArrayList<>();
        for (int i = 0; i < TREND_DAYS; i++) {
            LocalDate date = startDate.plusDays(i);
            Integer count = countMap.getOrDefault(date, 0);
            Double avg = count == 0 ? 0.0 : toDouble(scoreSum.get(date) * 1.0 / count);
            items.add(new DataOverviewResponseDTO.EmotionTrendItem(date.format(DAY_FMT), avg, count.longValue()));
        }
        return items;
    }

    // 咨询会话统计：总会话数、平均时长、每日会话数与参与用户数
    private DataOverviewResponseDTO.ConsultationStats buildConsultationStats(List<ConsultationSession> sessions,
                                                                            LocalDate startDate) {
        DataOverviewResponseDTO.ConsultationStats stats = new DataOverviewResponseDTO.ConsultationStats();
        stats.setTotalSessions(consultationSessionMapper.selectCount(null));
        stats.setAvgDurationMinutes(getAvgDurationMinutes());

        Map<LocalDate, Long> sessionCountMap = new HashMap<>();
        Map<LocalDate, Set<Long>> userMap = new HashMap<>();
        for (ConsultationSession session : sessions) {
            if(session.getStartedAt() == null) {
                continue;
            }
            LocalDate date = session.getStartedAt().toLocalDate();
            sessionCountMap.merge(date, 1L, Long::sum);
            if(session.getUserId() != null) {
                userMap.computeIfAbsent(date, key -> new HashSet<>()).add(session.getUserId());
            }
        }

        List<DataOverviewResponseDTO.DailyConsultationItem> dailyTrend = new ArrayList<>();
        for (int i = 0; i < TREND_DAYS; i++) {
            LocalDate date = startDate.plusDays(i);
            long sessionCount = sessionCountMap.getOrDefault(date, 0L);
            long userCount = userMap.getOrDefault(date, new HashSet<>()).size();
            dailyTrend.add(new DataOverviewResponseDTO.DailyConsultationItem(date.format(DAY_FMT), sessionCount, userCount));
        }
        stats.setDailyTrend(dailyTrend);
        return stats;
    }

    // 平均会话时长（分钟）：用最后一条消息时间 - 会话开始时间求平均
    private Double getAvgDurationMinutes() {
        List<ConsultationSession> sessions = consultationSessionMapper.selectList(null);
        if(sessions.isEmpty()) {
            return 0.0;
        }
        QueryWrapper<org.example.aispingboot.entity.ConsultationMessage> queryWrapper = new QueryWrapper<>();
        queryWrapper.select("session_id AS sessionId", "MAX(created_at) AS lastTime").groupBy("session_id");
        List<Map<String, Object>> maps = consultationMessageMapper.selectMaps(queryWrapper);

        Map<Long, LocalDateTime> lastTimeMap = new HashMap<>();
        for (Map<String, Object> map : maps) {
            Object sessionId = map.get("sessionId");
            Object lastTime = map.get("lastTime");
            if(sessionId != null && lastTime != null) {
                lastTimeMap.put(Long.valueOf(sessionId.toString()), toLocalDateTime(lastTime));
            }
        }

        long totalMinutes = 0;
        int validCount = 0;
        for (ConsultationSession session : sessions) {
            LocalDateTime startedAt = session.getStartedAt();
            LocalDateTime lastTime = lastTimeMap.get(session.getId());
            if(startedAt == null || lastTime == null || lastTime.isBefore(startedAt)) {
                continue;
            }
            totalMinutes += Duration.between(startedAt, lastTime).toMinutes();
            validCount++;
        }
        if(validCount == 0) {
            return 0.0;
        }
        return toDouble(totalMinutes * 1.0 / validCount);
    }

    // 用户活跃度趋势：每日活跃用户、新增用户、日记用户、咨询用户
    private List<DataOverviewResponseDTO.UserActivityItem> buildUserActivity(LocalDate startDate,
                                                                            List<ConsultationSession> sessions,
                                                                            List<EmotionDiary> diaries) {
        // 新增用户
        LambdaQueryWrapper<User> userQuery = new LambdaQueryWrapper<>();
        userQuery.ge(User::getCreatedAt, startDate.atStartOfDay());
        Map<LocalDate, Long> newUserMap = new HashMap<>();
        for (User user : userMapper.selectList(userQuery)) {
            if(user.getCreatedAt() != null) {
                newUserMap.merge(user.getCreatedAt().toLocalDate(), 1L, Long::sum);
            }
        }

        // 咨询用户
        Map<LocalDate, Set<Long>> consultationUserMap = new HashMap<>();
        for (ConsultationSession session : sessions) {
            if(session.getStartedAt() != null && session.getUserId() != null) {
                consultationUserMap.computeIfAbsent(session.getStartedAt().toLocalDate(), key -> new HashSet<>())
                        .add(session.getUserId());
            }
        }

        // 日记用户
        Map<LocalDate, Set<Long>> diaryUserMap = new HashMap<>();
        for (EmotionDiary diary : diaries) {
            if(diary.getDiaryDate() != null && diary.getUserId() != null) {
                diaryUserMap.computeIfAbsent(diary.getDiaryDate(), key -> new HashSet<>())
                        .add(diary.getUserId());
            }
        }

        List<DataOverviewResponseDTO.UserActivityItem> items = new ArrayList<>();
        for (int i = 0; i < TREND_DAYS; i++) {
            LocalDate date = startDate.plusDays(i);
            Set<Long> activeUsers = new HashSet<>();
            activeUsers.addAll(consultationUserMap.getOrDefault(date, new HashSet<>()));
            activeUsers.addAll(diaryUserMap.getOrDefault(date, new HashSet<>()));
            items.add(new DataOverviewResponseDTO.UserActivityItem(
                    date.format(DAY_FMT),
                    (long) activeUsers.size(),
                    newUserMap.getOrDefault(date, 0L),
                    (long) diaryUserMap.getOrDefault(date, new HashSet<>()).size(),
                    (long) consultationUserMap.getOrDefault(date, new HashSet<>()).size()));
        }
        return items;
    }

    // 查询指定日期之后的会话
    private List<ConsultationSession> getSessionsSince(LocalDate startDate) {
        LambdaQueryWrapper<ConsultationSession> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.ge(ConsultationSession::getStartedAt, startDate.atStartOfDay());
        return consultationSessionMapper.selectList(queryWrapper);
    }

    // 查询指定日期之后的情绪日记（按记录日期）
    private List<EmotionDiary> getDiariesSince(LocalDate startDate) {
        LambdaQueryWrapper<EmotionDiary> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.ge(EmotionDiary::getDiaryDate, startDate);
        return emotionDiaryMapper.selectList(queryWrapper);
    }

    // 数值转double并保留1位小数
    private Double toDouble(Object value) {
        return BigDecimal.valueOf(Double.parseDouble(value.toString())).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    // 数据库返回的时间转LocalDateTime
    private LocalDateTime toLocalDateTime(Object value) {
        if(value instanceof LocalDateTime) {
            return (LocalDateTime) value;
        }
        if(value instanceof java.sql.Timestamp) {
            return ((java.sql.Timestamp) value).toLocalDateTime();
        }
        return LocalDateTime.parse(value.toString().replace(' ', 'T'));
    }
}
