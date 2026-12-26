package com.edushare.statistics.controller;

import com.edushare.common.response.Result;
import com.edushare.security.context.LoginUserContext;
import com.edushare.statistics.dto.GroupStats;
import com.edushare.statistics.dto.PersonalStats;
import com.edushare.statistics.service.StatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

/** 个人与群体统计接口（FR-037~FR-047 数据聚合） */
@Tag(name = "学习统计", description = "个人统计 / 课程群体聚合")
@RestController
@RequestMapping("/api/v1/statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @Operation(summary = "个人知识点统计（FR-037，含免责声明）")
    @GetMapping("/personal")
    public Result<PersonalStats> personal() {
        return Result.ok(statisticsService.personalStats(LoginUserContext.getUserId()));
    }

    @Operation(summary = "课程群体匿名聚合（FR-041，人数不足不下发细分）")
    @GetMapping("/courses/{offeringId}/group")
    public Result<GroupStats> group(@PathVariable Long offeringId) {
        return Result.ok(statisticsService.groupStats(LoginUserContext.getUserId(), offeringId));
    }
}
