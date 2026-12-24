package com.taskflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.PageResult;
import com.taskflow.common.R;
import com.taskflow.common.util.SecurityUtils;
import com.taskflow.service.TaskService;
import com.taskflow.vo.StatusLogVO;
import com.taskflow.vo.TaskVO;
import com.taskflow.vo.ReviewBriefVO;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskService tasks;
    public TaskController(TaskService tasks) { this.tasks = tasks; }

    @GetMapping
    public R<PageResult<TaskVO>> list(@RequestParam Map<String, String> query) {
        return R.ok(tasks.list(SecurityUtils.currentUserId(), query));
    }
    @GetMapping("/board")
    public R<Map<String, Object>> board(@RequestParam Map<String, String> query) {
        return R.ok(tasks.board(SecurityUtils.currentUserId(), query));
    }
    @PostMapping
    public R<TaskVO> create(@RequestBody JsonNode body) { return R.ok(tasks.create(SecurityUtils.currentUserId(), body)); }
    @GetMapping("/{id}")
    public R<TaskVO> get(@PathVariable long id) { return R.ok(tasks.get(SecurityUtils.currentUserId(), id)); }
    @PatchMapping("/{id}")
    public R<TaskVO> update(@PathVariable long id, @RequestBody JsonNode body) {
        return R.ok(tasks.update(SecurityUtils.currentUserId(), id, body));
    }
    @PatchMapping("/{id}/priority")
    public R<TaskVO> priority(@PathVariable long id, @RequestBody JsonNode body) {
        return R.ok(tasks.priority(SecurityUtils.currentUserId(), id, body));
    }
    @PatchMapping("/{id}/status")
    public R<TaskVO> status(@PathVariable long id, @RequestBody JsonNode body) {
        return R.ok(tasks.status(SecurityUtils.currentUserId(), id, body));
    }
    @GetMapping("/{id}/status-logs")
    public R<List<StatusLogVO>> logs(@PathVariable long id) { return R.ok(tasks.logs(SecurityUtils.currentUserId(), id)); }
    @PatchMapping("/{id}/plan-date")
    public R<TaskVO> planDate(@PathVariable long id, @RequestBody JsonNode body) {
        return R.ok(tasks.planDate(SecurityUtils.currentUserId(), id, body));
    }
    @GetMapping("/{id}/reviews")
    public R<List<ReviewBriefVO>> reviews(@PathVariable long id) {
        return R.ok(tasks.reviews(SecurityUtils.currentUserId(), id));
    }
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable long id) { tasks.delete(SecurityUtils.currentUserId(), id); return R.ok(); }
}
