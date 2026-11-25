package com.housekeeping.controller;

import com.housekeeping.common.R;
import com.housekeeping.common.RequireRole;
import com.housekeeping.service.StatsService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 统计：看板数据、总览卡、订单经营指标、可选月份 */
@RestController
@RequestMapping("/api/stat")
public class StatsController {

    private final StatsService statsService;

    public StatsController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/overview")
    public R<Map<String, Object>> overview() {
        return R.ok(statsService.overview());
    }

    @GetMapping("/dashboard")
    @RequireRole({"admin", "dispatcher"})
    public R<Map<String, Object>> dashboard() {
        return R.ok(statsService.dashboard());
    }

    @GetMapping("/order")
    public R<Map<String, Object>> order(@RequestParam(required = false) String month) {
        return R.ok(statsService.orderStats(month));
    }

    @GetMapping("/months")
    public R<List<String>> months() {
        return R.ok(statsService.months());
    }
}
