package com.taskflow.controller;

import com.taskflow.common.R;
import com.taskflow.common.util.SecurityUtils;
import com.taskflow.service.StatisticsService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/statistics")
public class StatisticsController {
    private final StatisticsService service;
    public StatisticsController(StatisticsService service) { this.service=service; }
    @GetMapping("/overview") public R<?> overview() { return R.ok(service.overview(SecurityUtils.currentUserId())); }
    @GetMapping("/task-trend") public R<?> trend(@RequestParam(defaultValue="day") String dimension) { return R.ok(service.trend(SecurityUtils.currentUserId(),dimension)); }
    @GetMapping("/priority-distribution") public R<?> priorities() { return R.ok(service.priorities(SecurityUtils.currentUserId())); }
    @GetMapping("/reviews") public R<?> reviews() { return R.ok(service.reviews(SecurityUtils.currentUserId())); }
}
