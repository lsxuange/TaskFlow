package com.taskflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.R;
import com.taskflow.common.util.SecurityUtils;
import com.taskflow.service.SettingService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/settings")
public class SettingController {
    private final SettingService service;
    public SettingController(SettingService service) { this.service=service; }
    @GetMapping public R<?> get() { return R.ok(service.get(SecurityUtils.currentUserId())); }
    @PatchMapping public R<?> update(@RequestBody JsonNode body) { return R.ok(service.update(SecurityUtils.currentUserId(),body)); }
}
