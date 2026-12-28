package org.example.aispingboot.controller;

import org.example.aispingboot.DTO.response.DataOverviewResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.service.DataAnalyticsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/data-analytics")
public class DataAnalyticsController {
    @Autowired
    private DataAnalyticsService dataAnalyticsService;

    // 获取综合数据分析概览
    @GetMapping("/overview")
    public Result<DataOverviewResponseDTO> getOverview() {
        return Result.ok(dataAnalyticsService.getOverview());
    }
}
