package com.taskflow.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.ErrorCode;
import com.taskflow.common.exception.BusinessException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;

/** Presence-aware PATCH input: missing and explicit null have different meanings. */
public final class JsonFields {
    private final JsonNode body;

    public JsonFields(JsonNode body, Set<String> allowed) {
        if (body == null || !body.isObject()) throw bad("请求体必须为 JSON 对象");
        body.fieldNames().forEachRemaining(name -> {
            if (!allowed.contains(name)) throw bad("不支持的字段：" + name);
        });
        this.body = body;
    }

    public boolean has(String name) { return body.has(name); }

    public String text(String name, String fallback, boolean nullable, int max) {
        if (!has(name)) return fallback;
        JsonNode value = body.get(name);
        if (value.isNull() && nullable) return null;
        if (!value.isTextual() || value.asText().length() > max
                || (!nullable && value.asText().isBlank())) throw bad(name + " 格式或长度有误");
        return value.asText();
    }

    public Long id(String name, Long fallback) {
        if (!has(name)) return fallback;
        JsonNode value = body.get(name);
        if (value.isNull()) return null;
        if (!value.isIntegralNumber() || !value.canConvertToLong() || value.longValue() < 1)
            throw bad(name + " 必须为正整数或 null");
        return value.longValue();
    }

    public int integer(String name, int fallback) {
        if (!has(name)) return fallback;
        JsonNode value = body.get(name);
        if (!value.isIntegralNumber() || !value.canConvertToInt()) throw bad(name + " 必须为整数");
        return value.intValue();
    }

    public LocalDate date(String name, LocalDate fallback) {
        if (!has(name)) return fallback;
        JsonNode value = body.get(name);
        if (value.isNull()) return null;
        if (!value.isTextual() || !value.asText().matches("\\d{4}-\\d{2}-\\d{2}"))
            throw bad(name + " 日期格式应为 yyyy-MM-dd");
        try {
            LocalDate date = LocalDate.parse(value.asText());
            if (date.getYear() < 1000 || date.getYear() > 9999) throw bad(name + " 日期超出范围");
            return date;
        } catch (DateTimeParseException ex) {
            throw bad(name + " 日期无效");
        }
    }

    public static String oneOf(String value, Set<String> values, String field) {
        if (value == null || !values.contains(value)) throw bad(field + " 枚举值无效");
        return value;
    }

    public static BusinessException bad(String message) {
        return new BusinessException(ErrorCode.BAD_REQUEST, message);
    }
}
