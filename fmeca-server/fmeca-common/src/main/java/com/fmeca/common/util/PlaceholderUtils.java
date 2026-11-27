package com.fmeca.common.util;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 模板占位符工具（M1-06）。
 *
 * 规范：模板文本中的可变部分写作 <code>{{变量名}}</code>，变量名允许中英文、数字、下划线与点，
 * 两侧可有空格（<code>{{ 设备编号 }}</code> 与 <code>{{设备编号}}</code> 等价）。
 * 套用模板时由调用方提供变量表；未提供值的占位符保持原样，由 {@link #unresolved} 列出人工补齐。
 */
public final class PlaceholderUtils {

    /** 占位符正则；分组 1 为变量名 */
    public static final String PLACEHOLDER_REGEX = "\\{\\{\\s*([^{}\\s]+)\\s*}}";

    private static final Pattern PLACEHOLDER = Pattern.compile(PLACEHOLDER_REGEX);

    private PlaceholderUtils() {
    }

    /** 提取全部占位符变量名（去重、按出现顺序） */
    public static List<String> extract(String text) {
        if (text == null || text.isEmpty()) {
            return List.of();
        }
        Set<String> names = new LinkedHashSet<>();
        Matcher m = PLACEHOLDER.matcher(text);
        while (m.find()) {
            names.add(m.group(1));
        }
        return new ArrayList<>(names);
    }

    /** 文本是否含占位符 */
    public static boolean has(String text) {
        return text != null && PLACEHOLDER.matcher(text).find();
    }

    /**
     * 列出未提供值的占位符（去重、按出现顺序）。
     * 变量表为 null、缺少该键、或值为 null/空白，都算未替换。
     */
    public static List<String> unresolved(String text, Map<String, ?> vars) {
        List<String> missing = new ArrayList<>();
        for (String name : extract(text)) {
            Object value = vars == null ? null : vars.get(name);
            if (value == null || value.toString().isBlank()) {
                missing.add(name);
            }
        }
        return missing;
    }

    /** 替换已知占位符；未提供值的保持 <code>{{变量名}}</code> 原样，便于事后定位 */
    public static String render(String text, Map<String, ?> vars) {
        if (!has(text)) {
            return text;
        }
        Matcher m = PLACEHOLDER.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            Object value = vars == null ? null : vars.get(m.group(1));
            String replacement = value == null || value.toString().isBlank()
                    ? m.group(0)
                    : value.toString();
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
