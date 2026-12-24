package com.taskflow.controller;
import com.taskflow.common.*;
import com.taskflow.common.util.SecurityUtils;
import com.taskflow.service.NotificationService;
import com.taskflow.vo.NotificationVO;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService service;
    public NotificationController(NotificationService service) { this.service=service; }
    @GetMapping public R<PageResult<NotificationVO>> list(@RequestParam Map<String,String> query) { return R.ok(service.list(SecurityUtils.currentUserId(),query)); }
    @GetMapping("/unread-count") public R<?> unread() { return R.ok(Map.of("count",service.unread(SecurityUtils.currentUserId()))); }
    @GetMapping("/{id}") public R<NotificationVO> get(@PathVariable long id) { return R.ok(service.get(SecurityUtils.currentUserId(),id)); }
    @PutMapping("/{id}/read") public R<?> read(@PathVariable long id) { service.read(SecurityUtils.currentUserId(),id); return R.ok(null); }
    @PutMapping("/read-all") public R<?> readAll() { return R.ok(Map.of("updatedCount",service.readAll(SecurityUtils.currentUserId()))); }
}
