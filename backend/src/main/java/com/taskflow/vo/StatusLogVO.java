package com.taskflow.vo;

import java.time.LocalDateTime;

public record StatusLogVO(Long id, String fromStatus, String toStatus, LocalDateTime createTime) {
}
