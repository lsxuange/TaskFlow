package com.taskflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.PageResult;
import com.taskflow.common.R;
import com.taskflow.common.util.SecurityUtils;
import com.taskflow.service.DemandPoolService;
import com.taskflow.vo.DemandPoolStatsVO;
import com.taskflow.vo.TaskVO;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks/pool")
public class DemandPoolController {
    private final DemandPoolService pool;

    public DemandPoolController(DemandPoolService pool) { this.pool = pool; }

    @GetMapping
    public R<PageResult<TaskVO>> list(@RequestParam Map<String, String> query) {
        return R.ok(pool.list(SecurityUtils.currentUserId(), query));
    }

    @GetMapping("/stats")
    public R<DemandPoolStatsVO> stats(@RequestParam Map<String, String> query) {
        return R.ok(pool.stats(SecurityUtils.currentUserId(), query));
    }

    @PostMapping("/schedule")
    public R<List<TaskVO>> schedule(@RequestBody JsonNode body) {
        return R.ok(pool.batchSchedule(SecurityUtils.currentUserId(), body));
    }
}
