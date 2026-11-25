package com.housekeeping.common;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 请求参数解析：前端传来的 JSON 值可能是 String 或 Number，
 * 这里统一转换，避免每个 Controller 重复写类型判断。
 */
public final class ParamUtil {

    private static final DateTimeFormatter[] DATE_PATTERNS = {
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("yyyy/MM/dd")
    };

    private ParamUtil() {
    }

    public static String str(Object o) {
        return o == null ? null : String.valueOf(o).trim();
    }

    public static Long longVal(Object o) {
        String s = str(o);
        if (s == null || s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return null;
        }
        return Long.valueOf(s);
    }

    public static Integer intVal(Object o) {
        String s = str(o);
        if (s == null || s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return null;
        }
        return Integer.valueOf(s);
    }

    public static BigDecimal decimal(Object o) {
        String s = str(o);
        if (s == null || s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return null;
        }
        return new BigDecimal(s);
    }

    /** 支持 yyyy-MM-dd / yyyy/MM/dd，空值返回 null */
    public static LocalDate date(Object o) {
        String s = str(o);
        if (s == null || s.isEmpty() || "null".equalsIgnoreCase(s)) {
            return null;
        }
        for (DateTimeFormatter f : DATE_PATTERNS) {
            try {
                return LocalDate.parse(s.length() > 10 ? s.substring(0, 10) : s, f);
            } catch (DateTimeParseException ignored) {
                // 尝试下一个格式
            }
        }
        throw new BizException(400, "日期格式不正确：" + s);
    }
}
