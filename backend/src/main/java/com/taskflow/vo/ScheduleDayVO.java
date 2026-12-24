package com.taskflow.vo;

import java.time.LocalDate;
import java.util.List;

public record ScheduleDayVO(LocalDate date, long total, long completed, List<TaskVO> tasks) {}
