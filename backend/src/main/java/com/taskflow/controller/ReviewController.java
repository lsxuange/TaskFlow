package com.taskflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.*;
import com.taskflow.common.util.SecurityUtils;
import com.taskflow.service.ReviewService;
import com.taskflow.vo.*;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {
    private final ReviewService reviews;
    public ReviewController(ReviewService reviews) { this.reviews=reviews; }
    @GetMapping public R<PageResult<ReviewBriefVO>> list(@RequestParam Map<String,String> query) { return R.ok(reviews.list(SecurityUtils.currentUserId(),query)); }
    @PostMapping public R<ReviewDetailVO> create(@RequestBody JsonNode body) { return R.ok(reviews.create(SecurityUtils.currentUserId(),body)); }
    @GetMapping("/daily") public R<ReviewDetailVO> daily(@RequestParam String date) { return R.ok(reviews.daily(SecurityUtils.currentUserId(),date)); }
    @GetMapping("/daily/related-tasks") public R<ReviewTasksVO> related(@RequestParam String date) { return R.ok(reviews.related(SecurityUtils.currentUserId(),date)); }
    @GetMapping("/{id}") public R<ReviewDetailVO> get(@PathVariable long id) { return R.ok(reviews.get(SecurityUtils.currentUserId(),id)); }
    @PatchMapping("/{id}") public R<ReviewDetailVO> update(@PathVariable long id,@RequestBody JsonNode body) { return R.ok(reviews.update(SecurityUtils.currentUserId(),id,body)); }
    @DeleteMapping("/{id}") public R<Void> delete(@PathVariable long id) { reviews.delete(SecurityUtils.currentUserId(),id);return R.ok(); }
}
