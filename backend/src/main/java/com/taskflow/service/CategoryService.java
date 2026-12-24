package com.taskflow.service;

import static com.taskflow.dto.JsonFields.bad;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.ErrorCode;
import com.taskflow.common.exception.BusinessException;
import com.taskflow.dto.JsonFields;
import com.taskflow.mapper.TaskStore;
import com.taskflow.vo.CategoryVO;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {
    private final TaskStore store;
    public CategoryService(TaskStore store) { this.store = store; }

    public List<CategoryVO> list(long userId) { return store.categories(userId); }

    @Transactional
    public CategoryVO create(long userId, JsonNode body) {
        JsonFields f = new JsonFields(body, Set.of("name", "color", "sortOrder"));
        String name = f.text("name", null, false, 50);
        if (name == null) throw bad("分类名称不能为空");
        long id = store.createCategory(userId, name, f.text("color", null, true, 20), f.integer("sortOrder", 0));
        return store.category(id, false).category();
    }

    @Transactional
    public CategoryVO update(long userId, long id, JsonNode body) {
        CategoryVO old = require(userId, id);
        JsonFields f = new JsonFields(body, Set.of("name", "color", "sortOrder"));
        store.updateCategory(id, f.text("name", old.name(), false, 50), f.text("color", old.color(), true, 20),
                f.integer("sortOrder", old.sortOrder()));
        return store.categories(userId).stream().filter(c -> c.id() == id).findFirst().orElseThrow();
    }

    @Transactional
    public void delete(long userId, long id) { require(userId, id); store.deleteCategory(id); }

    private CategoryVO require(long userId, long id) {
        var category = store.category(id, true);
        if (category == null) throw new BusinessException(ErrorCode.NOT_FOUND, "分类不存在");
        if (category.userId() != userId) throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作此分类");
        return category.category();
    }
}
