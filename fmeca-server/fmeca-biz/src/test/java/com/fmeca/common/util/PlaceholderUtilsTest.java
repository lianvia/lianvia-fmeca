package com.fmeca.common.util;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 模板占位符工具（M1-06） */
class PlaceholderUtilsTest {

    @Test
    void extractsNamesInOrderWithoutDuplicates() {
        List<String> names = PlaceholderUtils.extract(
                "轴承温度≤{{温度上限}}℃，{{ 设备名称 }} 振动≤{{振动上限}}，复测温度≤{{温度上限}}℃");
        assertEquals(List.of("温度上限", "设备名称", "振动上限"), names);
    }

    @Test
    void ignoresTextWithoutPlaceholder() {
        assertTrue(PlaceholderUtils.extract("≤70℃、无异常异音、无渗漏").isEmpty());
        assertTrue(PlaceholderUtils.extract(null).isEmpty());
        assertTrue(PlaceholderUtils.extract("").isEmpty());
        assertFalse(PlaceholderUtils.has("≤70℃、无异常异音、无渗漏"));
    }

    @Test
    void listsUnresolvedWhenValueMissingOrBlank() {
        String text = "补脂量记录：{{设备编号}} / {{补脂人}} / {{复核人}}";
        List<String> missing = PlaceholderUtils.unresolved(text,
                Map.of("设备编号", "EQ-PK1-001", "补脂人", " "));
        assertEquals(List.of("补脂人", "复核人"), missing);
        // 变量表为空时全部未替换
        assertEquals(List.of("设备编号", "补脂人", "复核人"), PlaceholderUtils.unresolved(text, Map.of()));
        assertEquals(List.of("设备编号", "补脂人", "复核人"), PlaceholderUtils.unresolved(text, null));
    }

    @Test
    void renderReplacesKnownAndKeepsUnknown() {
        String text = "{{设备名称}} 轴承温度≤{{温度上限}}℃，由 {{复核人}} 复核";
        String out = PlaceholderUtils.render(text, Map.of("设备名称", "输送减速机", "温度上限", "70"));
        assertEquals("输送减速机 轴承温度≤70℃，由 {{复核人}} 复核", out);
        assertEquals(List.of("复核人"), PlaceholderUtils.unresolved(out, Map.of()));
    }
}
