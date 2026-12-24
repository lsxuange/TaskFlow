package com.taskflow.common;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record R<T>(int code, String message, T data) {

    public static <T> R<T> ok(T data) {
        return new R<>(200, "success", data);
    }

    public static R<Void> ok() {
        return ok(null);
    }

    public static R<Void> error(int code, String message) {
        return new R<>(code, message, null);
    }
}
