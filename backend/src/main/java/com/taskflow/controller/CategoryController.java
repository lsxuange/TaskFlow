package com.taskflow.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.R;
import com.taskflow.common.util.SecurityUtils;
import com.taskflow.service.CategoryService;
import com.taskflow.vo.CategoryVO;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {
    private final CategoryService categories;
    public CategoryController(CategoryService categories) { this.categories = categories; }
    @GetMapping
    public R<List<CategoryVO>> list() { return R.ok(categories.list(SecurityUtils.currentUserId())); }
    @PostMapping
    public R<CategoryVO> create(@RequestBody JsonNode body) {
        return R.ok(categories.create(SecurityUtils.currentUserId(), body));
    }
    @PatchMapping("/{id}")
    public R<CategoryVO> update(@PathVariable long id, @RequestBody JsonNode body) {
        return R.ok(categories.update(SecurityUtils.currentUserId(), id, body));
    }
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable long id) { categories.delete(SecurityUtils.currentUserId(), id); return R.ok(); }
}
