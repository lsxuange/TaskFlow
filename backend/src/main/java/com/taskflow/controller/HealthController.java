package com.taskflow.controller;

import com.taskflow.common.ErrorCode;
import com.taskflow.common.R;
import com.taskflow.common.exception.BusinessException;
import com.taskflow.mapper.DatabaseHealthMapper;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final DatabaseHealthMapper databaseHealthMapper;

    public HealthController(DatabaseHealthMapper databaseHealthMapper) {
        this.databaseHealthMapper = databaseHealthMapper;
    }

    @GetMapping("/api/health")
    public R<Map<String, String>> health() {
        try {
            databaseHealthMapper.ping();
        } catch (DataAccessException exception) {
            throw new BusinessException(ErrorCode.DATABASE_UNAVAILABLE);
        }
        return R.ok(Map.of("database", "UP"));
    }
}
