package com.taskflow.vo;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ReviewBriefVO(Long id, String reviewType, String title, String summary,
        LocalDate reviewDate, Long taskId, String taskTitle, LocalDateTime createTime, LocalDateTime updateTime) {}
