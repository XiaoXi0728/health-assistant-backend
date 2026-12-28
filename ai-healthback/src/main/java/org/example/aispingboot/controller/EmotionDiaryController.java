package org.example.aispingboot.controller;

import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.aispingboot.DTO.command.EmotionDiarySaveDTO;
import org.example.aispingboot.DTO.response.EmotionDiaryResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.entity.EmotionDiary;
import org.example.aispingboot.service.EmotionDiaryService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/emotion-diary")
public class EmotionDiaryController {
    @Autowired
    private EmotionDiaryService emotionDiaryService;

    // 管理端分页查询情绪日记（用户端/管理端共用，条件均可选）
    @GetMapping("/admin/page")
    public Result<Page<EmotionDiaryResponseDTO>> listDiaries(
            @RequestParam(value = "current", required = false) Integer current,
            @RequestParam(value = "size", required = false) Integer size,
            @RequestParam(value = "userId", required = false) Long userId,
            @RequestParam(value = "minMoodScore", required = false) Integer minMoodScore,
            @RequestParam(value = "maxMoodScore", required = false) Integer maxMoodScore,
            @RequestParam(value = "dominantEmotion", required = false) String dominantEmotion) {
        int currentPage = current == null ? 1 : current;
        int pageSize = size == null ? 10 : size;
        Page<EmotionDiaryResponseDTO> page = emotionDiaryService.listDiaries(currentPage, pageSize, userId,
                minMoodScore, maxMoodScore, dominantEmotion);
        return Result.ok(page);
    }

    // 管理端删除情绪日记
    @DeleteMapping("/admin/{id}")
    public Result<Void> deleteDiary(@PathVariable("id") Long id) {
        if(!emotionDiaryService.deleteDiary(id)) {
            return Result.error(ResultCode.BUSINESS_ERROR.getCode(), "情绪日记不存在", null);
        }
        return Result.ok();
    }

    // 新增情绪日记（JSON 请求体，兼容 form-data）
    @PostMapping
    public Result<EmotionDiary> createDiary(
            @RequestBody(required = false) EmotionDiarySaveDTO body,
            @RequestParam(value = "diaryDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate diaryDate,
            @RequestParam(value = "moodScore", required = false) Integer moodScore,
            @RequestParam(value = "dominantEmotion", required = false) String dominantEmotion,
            @RequestParam(value = "emotionTriggers", required = false) String emotionTriggers,
            @RequestParam(value = "diaryContent", required = false) String diaryContent,
            @RequestParam(value = "sleepQuality", required = false) Integer sleepQuality,
            @RequestParam(value = "stressLevel", required = false) Integer stressLevel) {
        boolean isJson = body != null;
        LocalDate targetDate = isJson ? parseDate(body.getDiaryDate()) : diaryDate;
        Integer targetMoodScore = isJson ? body.getMoodScore() : moodScore;
        if(targetDate == null || targetMoodScore == null) {
            return Result.error(ResultCode.BUSINESS_ERROR.getCode(), "记录日期和情绪评分不能为空", null);
        }

        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
        Long userId = jwt.getClaim("userId").asLong();

        EmotionDiary diary = emotionDiaryService.saveDiary(userId, targetDate, targetMoodScore,
                isJson ? body.getDominantEmotion() : dominantEmotion,
                isJson ? body.getEmotionTriggers() : emotionTriggers,
                isJson ? body.getDiaryContent() : diaryContent,
                isJson ? body.getSleepQuality() : sleepQuality,
                isJson ? body.getStressLevel() : stressLevel);
        return Result.ok(diary);
    }

    // 解析 yyyy-MM-dd 格式日期
    private LocalDate parseDate(String date) {
        if(date == null || date.isBlank()) {
            return null;
        }
        return LocalDate.parse(date.trim(), DateTimeFormatter.ofPattern("yyyy-MM-dd"));
    }
}
