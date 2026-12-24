package com.taskflow.vo;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record ReviewDetailVO(Long id, String reviewType, String title, String summary,
        LocalDate reviewDate, Long taskId, String taskTitle, LocalDateTime createTime, LocalDateTime updateTime,
        String achievements, String actualResult, String problems, String lessons, String improvementPlan,
        String background, String targetResult) {}
