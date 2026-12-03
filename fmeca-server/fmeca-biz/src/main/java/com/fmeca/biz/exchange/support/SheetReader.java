package com.fmeca.biz.exchange.support;

import cn.idev.excel.FastExcel;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 两阶段导入的解析器（03 §5.10）：headRowNumber(0) 读入含表头的全部行，
 * 表头按"中文名→列号"索引（列顺序无关），逐行展开为 header→文本。
 * 单元格一律按字符串读，日期/数值在导入器内解析并报行级错误。
 */
public final class SheetReader {

    private SheetReader() {
    }

    public static SheetData read(InputStream in, List<String> expectedHeaders) {
        List<Map<Integer, String>> raw;
        try {
            raw = FastExcel.read(in).sheet(0).headRowNumber(0).doReadSync();
        } catch (ImportStructureException e) {
            throw e;
        } catch (Exception e) {
            throw new ImportStructureException(List.of(new RowError(1, "-", "文件无法解析为 Excel：" + e.getMessage())));
        }
        if (raw == null || raw.isEmpty()) {
            throw new ImportStructureException(List.of(new RowError(1, "-", "工作表为空")));
        }

        Map<Integer, String> headerRow = raw.get(0);
        Map<String, Integer> idx = new LinkedHashMap<>();
        for (Map.Entry<Integer, String> e : headerRow.entrySet()) {
            String name = e.getValue() == null ? "" : e.getValue().trim();
            if (!name.isEmpty() && !idx.containsKey(name)) {
                idx.put(name, e.getKey());
            }
        }
        List<RowError> missing = expectedHeaders.stream()
                .filter(h -> !idx.containsKey(h))
                .map(h -> new RowError(1, h, "缺少必需列「" + h + "」"))
                .toList();
        if (!missing.isEmpty()) {
            throw new ImportStructureException(missing);
        }

        List<Map<String, String>> rows = new ArrayList<>();
        for (int r = 1; r < raw.size(); r++) {
            Map<Integer, String> cells = raw.get(r);
            Map<String, String> row = new LinkedHashMap<>();
            boolean empty = true;
            for (Map.Entry<String, Integer> e : idx.entrySet()) {
                String v = cells.get(e.getValue());
                v = v == null ? "" : v.trim();
                if (!v.isEmpty()) {
                    empty = false;
                }
                row.put(e.getKey(), v);
            }
            if (!empty) {
                rows.add(row);
            }
        }
        return new SheetData(new ArrayList<>(idx.keySet()), rows);
    }
}
