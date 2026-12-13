package org.example.aispingboot.controller;

import org.example.aispingboot.DTO.response.DataAnalyticsResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.service.AnalyticsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/data-analytics")
public class DataAnalyticsController {

    @Autowired
    private AnalyticsService analyticsService;

    /**
     * 后台数据看板总览
     */
    @GetMapping("/overview")
    public Result<DataAnalyticsResponseDTO> overview() {
        return Result.ok(analyticsService.overview());
    }
}
