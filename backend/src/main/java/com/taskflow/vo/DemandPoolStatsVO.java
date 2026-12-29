package com.taskflow.vo;

import java.util.Map;

public record DemandPoolStatsVO(long total, Map<String, Long> byStatus, Map<String, Long> byPriority) {
}
