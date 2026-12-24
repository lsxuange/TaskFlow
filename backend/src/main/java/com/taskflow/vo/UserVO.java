package com.taskflow.vo;

import java.time.LocalDateTime;

public record UserVO(
        Long id,
        String username,
        String nickname,
        String avatar,
        String role,
        Integer status,
        LocalDateTime createTime) {
}
