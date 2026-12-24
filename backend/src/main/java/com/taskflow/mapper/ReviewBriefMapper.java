package com.taskflow.mapper;

import com.taskflow.vo.ReviewBriefVO;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.RowMapper;

/** Shared brief projection for T11 and the later review/statistics modules. */
public class ReviewBriefMapper implements RowMapper<ReviewBriefVO> {
    @Override
    public ReviewBriefVO mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new ReviewBriefVO(rs.getLong("id"), rs.getString("review_type"), rs.getString("title"),
                summary(rs.getString("lessons"), rs.getString("achievements"), rs.getString("actual_result"),
                        rs.getString("problems"), rs.getString("improvement_plan"),
                        rs.getString("background"), rs.getString("target_result")),
                rs.getObject("review_date", LocalDate.class), rs.getObject("task_id", Long.class),
                rs.getString("task_title"), rs.getObject("create_time", LocalDateTime.class),
                rs.getObject("update_time", LocalDateTime.class));
    }

    public static String summary(String... values) {
        for (String value : values) {
            if (value == null || value.isBlank()) continue;
            return value.codePointCount(0, value.length()) <= 100 ? value
                    : value.substring(0, value.offsetByCodePoints(0, 99)) + "…";
        }
        return null;
    }
}
