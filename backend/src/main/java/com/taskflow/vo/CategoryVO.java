package com.taskflow.vo;

public record CategoryVO(Long id, String name, String color, int sortOrder, long taskCount) {
}
