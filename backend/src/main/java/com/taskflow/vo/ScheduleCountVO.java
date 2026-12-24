package com.taskflow.vo;

import java.time.LocalDate;

public record ScheduleCountVO(LocalDate date, long total, long completed) {}
