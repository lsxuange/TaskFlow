package com.taskflow.controller;

import com.taskflow.common.PageResult;
import com.taskflow.common.R;
import com.taskflow.common.util.SecurityUtils;
import com.taskflow.service.ScheduleService;
import com.taskflow.vo.*;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/schedule")
public class ScheduleController {
    private final ScheduleService schedule;
    public ScheduleController(ScheduleService schedule) { this.schedule = schedule; }
    @GetMapping("/month")
    public R<List<ScheduleCountVO>> month(@RequestParam Map<String, String> query) {
        return R.ok(schedule.month(SecurityUtils.currentUserId(), query));
    }
    @GetMapping("/week")
    public R<List<ScheduleCountVO>> week(@RequestParam(required = false) String startDate) {
        return R.ok(schedule.week(SecurityUtils.currentUserId(), startDate));
    }
    @GetMapping("/day")
    public R<ScheduleDayVO> day(@RequestParam(required = false) String date) {
        return R.ok(schedule.day(SecurityUtils.currentUserId(), date));
    }
    @GetMapping("/unscheduled")
    public R<PageResult<TaskVO>> unscheduled(@RequestParam Map<String, String> query) {
        return R.ok(schedule.unscheduled(SecurityUtils.currentUserId(), query));
    }
}
