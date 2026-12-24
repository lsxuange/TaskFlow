package com.taskflow.vo;
import java.time.LocalDateTime;
public record NotificationVO(Long id, Long taskId, String type, String title, String content,
        boolean isRead, LocalDateTime readTime, LocalDateTime createTime) {}
