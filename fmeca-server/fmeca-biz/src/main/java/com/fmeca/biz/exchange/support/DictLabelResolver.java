package com.fmeca.biz.exchange.support;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fmeca.framework.sys.domain.SysDictData;
import com.fmeca.framework.sys.mapper.SysDictDataMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * 中文枚举 → 系统码 解析器（03 §5.10：映射集中在这一处，不散落在各行解析里）。
 * 数据源 sys_dict_data（全局表，行数小）；缓存 5 分钟，导入量大时可手动 refresh()。
 *
 * 特例：criticality 字典值为 H/M/L，但业务落库码是 HIGH/MID/LOW（M1-02 口径），
 * 用 criticalityCode() 单独映射。
 */
@Service
@RequiredArgsConstructor
public class DictLabelResolver {

    private static final long TTL_SECONDS = 300;

    private final SysDictDataMapper dictMapper;

    private volatile Map<String, Map<String, String>> cache = Map.of();
    private volatile Instant loadedAt = Instant.EPOCH;

    /** label→value，找不到返回 null（是否报错由调用方决定） */
    public String codeOf(String dictType, String label) {
        String key = label == null ? "" : label.trim();
        if (key.isEmpty()) {
            return null;
        }
        Map<String, String> m = current().get(dictType);
        return m == null ? null : m.get(key);
    }

    /** 关键性：高/中/低 → HIGH/MID/LOW；已是大写码则原样返回 */
    public String criticalityCode(String label) {
        String key = label == null ? "" : label.trim();
        return switch (key) {
            case "高", "HIGH" -> "HIGH";
            case "中", "MID", "M" -> "MID";
            case "低", "LOW" -> "LOW";
            default -> null;
        };
    }

    public synchronized void refresh() {
        Map<String, Map<String, String>> fresh = new HashMap<>();
        for (SysDictData d : dictMapper.selectList(new QueryWrapper<>())) {
            fresh.computeIfAbsent(d.getDictType(), k -> new HashMap<>())
                    .put(d.getDictLabel() == null ? "" : d.getDictLabel().trim(), d.getDictValue());
        }
        cache = fresh;
        loadedAt = Instant.now();
    }

    private Map<String, Map<String, String>> current() {
        if (Instant.now().isAfter(loadedAt.plusSeconds(TTL_SECONDS))) {
            refresh();
        }
        return cache;
    }
}
