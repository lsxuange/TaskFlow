package com.taskflow.service;

import static com.taskflow.dto.JsonFields.bad;
import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.ErrorCode;
import com.taskflow.common.PageResult;
import com.taskflow.common.exception.BusinessException;
import com.taskflow.dto.JsonFields;
import com.taskflow.mapper.AdminStore;
import com.taskflow.vo.UserVO;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdminService {
    private final AdminStore store;
    public AdminService(AdminStore store) { this.store = store; }
    public PageResult<UserVO> list(Map<String,String> query) {
        int page = number(query, "page", 1, 1, Integer.MAX_VALUE);
        int size = number(query, "pageSize", 10, 1, 50);
        var where = new StringBuilder(" WHERE 1=1");
        var args = new ArrayList<Object>();
        String keyword = query.getOrDefault("keyword", "").trim();
        if (!keyword.isEmpty()) {
            // Escape LIKE wildcards so a keyword remains a literal substring.
            String pattern = "%" + keyword.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            where.append(" AND (username LIKE ? ESCAPE '!' OR nickname LIKE ? ESCAPE '!')");
            args.add(pattern); args.add(pattern);
        }
        if (query.containsKey("status")) {
            where.append(" AND status=?"); args.add(number(query, "status", 1, 0, 1));
        }
        long total = store.count(where.toString(), args);
        return new PageResult<>(store.list(where.toString(), args, size, (long)(page-1)*size), total, page, size);
    }
    public UserVO get(long id) {
        UserVO user = store.find(id);
        if (user == null) throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        return user;
    }
    @Transactional
    public UserVO status(long actor, long id, JsonNode body) {
        JsonFields fields = new JsonFields(body, Set.of("status"));
        if (!fields.has("status")) throw bad("status 必填");
        int status = fields.integer("status", 1);
        if (status != 0 && status != 1) throw bad("status 必须为 0 或 1");
        get(id);
        if (actor == id && status == 0) throw bad("管理员不能禁用自己");
        store.status(id, status);
        return get(id);
    }
    public Map<String,Object> statistics() { return store.statistics(); }
    private static int number(Map<String,String> query, String key, int fallback, int min, int max) {
        if (!query.containsKey(key)) return fallback;
        try {
            int value = Integer.parseInt(query.get(key));
            if (value < min || value > max) throw bad(key + " 超出范围");
            return value;
        } catch (NumberFormatException ex) { throw bad(key + " 必须为整数"); }
    }
}
