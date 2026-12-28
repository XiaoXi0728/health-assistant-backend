package org.example.aispingboot.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.aispingboot.AIService.EmotionAnalysisService;
import org.example.aispingboot.DTO.response.EmotionDiaryResponseDTO;
import org.example.aispingboot.entity.EmotionDiary;
import org.example.aispingboot.entity.User;
import org.example.aispingboot.mapper.EmotionDiaryMapper;
import org.example.aispingboot.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
public class EmotionDiaryService {
    @Autowired
    private EmotionDiaryMapper emotionDiaryMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private EmotionAnalysisService emotionAnalysisService;

    // 删除情绪日记，不存在返回 false
    public boolean deleteDiary(Long id) {
        if(emotionDiaryMapper.selectById(id) == null) {
            return false;
        }
        emotionDiaryMapper.deleteById(id);
        return true;
    }

    // 管理端分页查询情绪日记，条件均可选
    public Page<EmotionDiaryResponseDTO> listDiaries(Integer current, Integer size, Long userId,
                                                     Integer minMoodScore, Integer maxMoodScore, String dominantEmotion) {
        Page<EmotionDiary> page = new Page<>(current, size);
        LambdaQueryWrapper<EmotionDiary> queryWrapper = new LambdaQueryWrapper<>();
        if(userId != null) {
            queryWrapper.eq(EmotionDiary::getUserId, userId);
        }
        if(minMoodScore != null) {
            queryWrapper.ge(EmotionDiary::getMoodScore, minMoodScore);
        }
        if(maxMoodScore != null) {
            queryWrapper.le(EmotionDiary::getMoodScore, maxMoodScore);
        }
        if(StrUtil.isNotBlank(dominantEmotion)) {
            queryWrapper.eq(EmotionDiary::getDominantEmotion, dominantEmotion);
        }
        queryWrapper.orderByDesc(EmotionDiary::getDiaryDate).orderByDesc(EmotionDiary::getId);
        emotionDiaryMapper.selectPage(page, queryWrapper);

        // 批量补用户信息
        List<Long> userIds = new ArrayList<>();
        for (EmotionDiary diary : page.getRecords()) {
            if(diary.getUserId() != null && !userIds.contains(diary.getUserId())) {
                userIds.add(diary.getUserId());
            }
        }
        Map<Long, User> userMap = new HashMap<>();
        if(!userIds.isEmpty()) {
            for (User user : userMapper.selectBatchIds(userIds)) {
                userMap.put(user.getId(), user);
            }
        }

        List<EmotionDiaryResponseDTO> records = new ArrayList<>();
        for (EmotionDiary diary : page.getRecords()) {
            EmotionDiaryResponseDTO dto = new EmotionDiaryResponseDTO();
            dto.setId(diary.getId());
            dto.setUserId(diary.getUserId());
            dto.setDiaryDate(diary.getDiaryDate());
            dto.setMoodScore(diary.getMoodScore());
            dto.setDominantEmotion(diary.getDominantEmotion());
            dto.setEmotionTriggers(diary.getEmotionTriggers());
            dto.setDiaryContent(diary.getDiaryContent());
            dto.setSleepQuality(diary.getSleepQuality());
            dto.setStressLevel(diary.getStressLevel());
            dto.setAiEmotionAnalysis(diary.getAiEmotionAnalysis());
            dto.setCreatedAt(diary.getCreatedAt());
            dto.setUpdatedAt(diary.getUpdatedAt());
            User user = userMap.get(diary.getUserId());
            if(user != null) {
                dto.setUsername(user.getUsername());
                dto.setNickname(user.getNickname());
            }
            records.add(dto);
        }

        Page<EmotionDiaryResponseDTO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(records);
        return result;
    }

    // 保存情绪日记：同一用户同一天已存在时更新，否则新增
    public EmotionDiary saveDiary(Long userId, LocalDate diaryDate, Integer moodScore, String dominantEmotion,
                                  String emotionTriggers, String diaryContent, Integer sleepQuality, Integer stressLevel) {
        LambdaQueryWrapper<EmotionDiary> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(EmotionDiary::getUserId, userId)
                .eq(EmotionDiary::getDiaryDate, diaryDate);
        EmotionDiary diary = emotionDiaryMapper.selectOne(queryWrapper);

        if(diary != null) {
            diary.setMoodScore(moodScore);
            diary.setDominantEmotion(dominantEmotion);
            diary.setEmotionTriggers(emotionTriggers);
            diary.setDiaryContent(diaryContent);
            diary.setSleepQuality(sleepQuality);
            diary.setStressLevel(stressLevel);
            emotionDiaryMapper.updateById(diary);
            generateAiAnalysis(diary);
            return diary;
        }

        diary = new EmotionDiary();
        diary.setUserId(userId);
        diary.setDiaryDate(diaryDate);
        diary.setMoodScore(moodScore);
        diary.setDominantEmotion(dominantEmotion);
        diary.setEmotionTriggers(emotionTriggers);
        diary.setDiaryContent(diaryContent);
        diary.setSleepQuality(sleepQuality);
        diary.setStressLevel(stressLevel);
        emotionDiaryMapper.insert(diary);
        generateAiAnalysis(diary);
        return diary;
    }

    // 异步调用大模型分析这条日记的情绪，结果写回 ai_emotion_analysis，失败不影响日记保存
    private void generateAiAnalysis(EmotionDiary diary) {
        Long diaryId = diary.getId();
        String analysisText = buildAnalysisText(diary);
        CompletableFuture.runAsync(() -> {
            try {
                Map<String, Object> analysis = emotionAnalysisService.analyze(analysisText);
                EmotionDiary update = new EmotionDiary();
                update.setId(diaryId);
                update.setAiEmotionAnalysis(JSONUtil.toJsonStr(analysis));
                update.setAiAnalysisUpdatedAt(LocalDateTime.now());
                emotionDiaryMapper.updateById(update);
            } catch (Exception e) {
                // 情绪分析失败时保留原有分析结果，不影响日记保存
            }
        });
    }

    // 把日记内容拼成给大模型分析的一段文本
    private String buildAnalysisText(EmotionDiary diary) {
        StringBuilder sb = new StringBuilder("这是一条用户填写的心情日记，请分析写日记用户的情绪状态。");
        sb.append("\n情绪评分：").append(diary.getMoodScore()).append("/10");
        if(StrUtil.isNotBlank(diary.getDominantEmotion())) {
            sb.append("\n自评主要情绪：").append(diary.getDominantEmotion());
        }
        if(diary.getSleepQuality() != null) {
            sb.append("\n睡眠质量：").append(diary.getSleepQuality()).append("/5");
        }
        if(diary.getStressLevel() != null) {
            sb.append("\n压力水平：").append(diary.getStressLevel()).append("/5");
        }
        if(StrUtil.isNotBlank(diary.getEmotionTriggers())) {
            sb.append("\n情绪触发因素：").append(diary.getEmotionTriggers());
        }
        if(StrUtil.isNotBlank(diary.getDiaryContent())) {
            sb.append("\n日记内容：").append(diary.getDiaryContent());
        }
        return sb.toString();
    }
}
