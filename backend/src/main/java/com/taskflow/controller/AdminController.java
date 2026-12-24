package com.taskflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.PageResult;
import com.taskflow.common.R;
import com.taskflow.common.util.SecurityUtils;
import com.taskflow.service.AdminService;
import com.taskflow.vo.UserVO;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService service;
    public AdminController(AdminService service) { this.service = service; }
    @GetMapping("/users") public R<PageResult<UserVO>> users(@RequestParam Map<String,String> query) { return R.ok(service.list(query)); }
    @GetMapping("/users/{id}") public R<UserVO> user(@PathVariable long id) { return R.ok(service.get(id)); }
    @PatchMapping("/users/{id}/status") public R<UserVO> status(@PathVariable long id, @RequestBody JsonNode body) {
        return R.ok(service.status(SecurityUtils.currentUserId(), id, body));
    }
    @GetMapping("/statistics") public R<Map<String,Object>> statistics() { return R.ok(service.statistics()); }
}
