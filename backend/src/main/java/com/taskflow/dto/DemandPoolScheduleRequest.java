package com.taskflow.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskflow.common.exception.BusinessException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.taskflow.dto.JsonFields.bad;

public record DemandPoolScheduleRequest(List<Long> taskIds, LocalDate planDate) {
    public static DemandPoolScheduleRequest parse(JsonNode body) {
        if (body == null || !body.isObject()) throw bad("请求体必须为 JSON 对象");
        Set<String> allowed = Set.of("taskIds", "planDate");
        body.fieldNames().forEachRemaining(name -> { if (!allowed.contains(name)) throw bad("不支持的字段：" + name); });
        JsonNode ids = body.get("taskIds");
        if (ids == null || !ids.isArray() || ids.isEmpty() || ids.size() > 100) throw bad("taskIds 必须为 1~100 个任务 ID");
        List<Long> values = new java.util.ArrayList<>();
        for (JsonNode id : ids) {
            if (!id.isIntegralNumber() || !id.canConvertToLong() || id.longValue() < 1) throw bad("taskIds 必须为正整数");
            values.add(id.longValue());
        }
        if (values.size() != new HashSet<>(values).size()) throw bad("taskIds 不能重复");
        JsonNode date = body.get("planDate");
        if (date == null || !date.isTextual() || !date.asText().matches("\\d{4}-\\d{2}-\\d{2}"))
            throw bad("planDate 必须为 yyyy-MM-dd 日期");
        try {
            LocalDate value = LocalDate.parse(date.asText());
            if (value.getYear() < 1000 || value.getYear() > 9999) throw bad("planDate 日期超出范围");
            return new DemandPoolScheduleRequest(values, value);
        } catch (DateTimeParseException ex) { throw bad("planDate 日期无效"); }
    }
}
