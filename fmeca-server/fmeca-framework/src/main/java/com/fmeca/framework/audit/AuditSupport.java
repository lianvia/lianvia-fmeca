package com.fmeca.framework.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** 审计辅助：对象 ⇄ Map，变化字段差集，超长截断 */
@Slf4j
@Component
public class AuditSupport {

    /** TEXT 字段上限 2KB（按字符数 2000 截断，UTF-8 下中文占 3 字节时仍有富余） */
    static final int TEXT_LIMIT = 2000;

    private static ObjectMapper mapper;

    public AuditSupport(ObjectMapper objectMapper) {
        AuditSupport.mapper = objectMapper;
    }

    static Map<String, Object> toMap(Object obj) {
        if (obj == null) {
            return null;
        }
        if (obj instanceof Map<?, ?> m) {
            Map<String, Object> copy = new LinkedHashMap<>();
            m.forEach((k, v) -> copy.put(String.valueOf(k), v));
            return copy;
        }
        try {
            return mapper.convertValue(obj, new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
            });
        } catch (Exception e) {
            log.warn("审计快照序列化失败: {}", obj.getClass().getName(), e);
            return null;
        }
    }

    /** 技术字段：差集时忽略，避免 rev/时间戳等噪声淹没有效变更 */
    private static final java.util.Set<String> TECHNICAL_FIELDS = java.util.Set.of(
            "id", "factoryId", "rev", "deleted",
            "createdBy", "createdAt", "updatedBy", "updatedAt");

    /**
     * 计算变化字段：只保留 after 中存在且与 before 不同的业务字段。
     * before 为空（新增）时返回 null，表示整条记录都是新增内容。
     */
    static Map<String, Object> diff(Map<String, Object> before, Map<String, Object> after) {
        if (after == null) {
            return null;
        }
        if (before == null) {
            return null;
        }
        Map<String, Object> changed = new LinkedHashMap<>();
        after.forEach((k, v) -> {
            if (TECHNICAL_FIELDS.contains(k)) {
                return;
            }
            Object old = before.get(k);
            if (!java.util.Objects.equals(old, v)) {
                changed.put(k, v);
            }
        });
        return changed;
    }

    /** 对应地进行裁剪，只保留 after 中出现的键（避免 before 带入无关字段） */
    static Map<String, Object> pick(Map<String, Object> source, Map<String, Object> keysFrom) {
        if (source == null || keysFrom == null) {
            return source;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        keysFrom.keySet().forEach(k -> {
            if (source.containsKey(k)) {
                out.put(k, source.get(k));
            }
        });
        return out;
    }

    static String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return truncate(mapper.writeValueAsString(value));
        } catch (Exception e) {
            log.warn("审计 JSON 序列化失败", e);
            return null;
        }
    }

    static String truncate(String text) {
        if (text == null || text.length() <= TEXT_LIMIT) {
            return text;
        }
        String marker = "...(truncated)";
        return text.substring(0, TEXT_LIMIT - marker.length()) + marker;
    }

    static String truncateText(String text) {
        return truncate(text);
    }
}
