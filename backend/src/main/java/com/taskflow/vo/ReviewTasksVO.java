package com.taskflow.vo;

import java.util.List;

public record ReviewTasksVO(List<TaskVO> planned, List<TaskVO> completed,
        List<TaskVO> unfinished, List<TaskVO> createdToday) {}
