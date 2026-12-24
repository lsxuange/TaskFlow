package com.taskflow.vo;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record TaskVO(Long id, Long categoryId, String categoryName, String title,
        String description, String attentionNotes, String priority, String status,
        LocalDate planDate, LocalDate deadline, LocalDate reminderDate,
        LocalDateTime completeTime, LocalDateTime createTime, LocalDateTime updateTime) {
}
