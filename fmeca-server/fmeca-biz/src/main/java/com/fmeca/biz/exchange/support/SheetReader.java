package com.fmeca.biz.exchange.support;

import cn.idev.excel.FastExcel;
import cn.idev.excel.context.AnalysisContext;
import cn.idev.excel.event.AnalysisEventListener;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 两阶段导入的解析器（03 §5.10）：headRowNumber(0) 读入含表头的全部行，
 * 表头按"中文名→列号"索引（列顺序无关），逐行展开为 header→文本。
 * 单元格一律按字符串读，日期/数值在导入器内解析并报行级错误。
 *
 * M5-06 增强：读取全部 Sheet，自动选择"表头包含全部必需列"的第一个 Sheet
 * ——支持合并型样本文件（如 01_设备与部件.xlsx：Sheet1=设备、Sheet2=部件）；
 * 单 Sheet 文件（M5-03 模板）行为不变。所有 Sheet 都不匹配时报结构错误
 * （以缺列最少的工作表为准，便于用户定位）。
 */
public final class SheetReader {

    private SheetReader() {
    }

    /** 原始工作表：编号 / 名称 / 含表头的行 */
    private record SheetRaw(int no, String name, List<Map<Integer, String>> rows) {
    }

    public static SheetData read(InputStream in, List<String> expectedHeaders) {
        List<SheetRaw> sheets = readAllSheets(in);
        if (sheets.isEmpty() || sheets.stream().allMatch(s -> s.rows().isEmpty())) {
            throw new ImportStructureException(List.of(new RowError(1, "-", "工作表为空")));
        }

        SheetRaw chosen = null;
        List<RowError> bestMissing = null;
        SheetRaw bestSheet = null;
        for (SheetRaw s : sheets) {
            List<RowError> missing = missingHeaders(s.rows(), expectedHeaders);
            if (bestSheet == null || (bestMissing != null && missing.size() < bestMissing.size())) {
                bestSheet = s;
                bestMissing = missing;
            }
            if (missing.isEmpty()) {
                chosen = s;
                break;
            }
        }
        if (chosen == null) {
            String where = sheets.size() > 1 ? "工作表「" + bestSheet.name() + "」" : "";
            List<RowError> errors = new ArrayList<>();
            for (RowError m : bestMissing) {
                errors.add(new RowError(1, m.column(), where + m.reason()));
            }
            throw new ImportStructureException(errors);
        }
        return toSheetData(chosen, expectedHeaders);
    }

    private static List<RowError> missingHeaders(List<Map<Integer, String>> rows, List<String> expectedHeaders) {
        Map<String, Integer> idx = headerIndex(rows);
        return expectedHeaders.stream()
                .filter(h -> !idx.containsKey(h))
                .map(h -> new RowError(1, h, "缺少必需列「" + h + "」"))
                .toList();
    }

    private static Map<String, Integer> headerIndex(List<Map<Integer, String>> rows) {
        Map<String, Integer> idx = new LinkedHashMap<>();
        if (rows.isEmpty()) {
            return idx;
        }
        for (Map.Entry<Integer, String> e : rows.get(0).entrySet()) {
            String name = e.getValue() == null ? "" : e.getValue().trim();
            if (!name.isEmpty() && !idx.containsKey(name)) {
                idx.put(name, e.getKey());
            }
        }
        return idx;
    }

    private static SheetData toSheetData(SheetRaw sheet, List<String> expectedHeaders) {
        Map<String, Integer> idx = headerIndex(sheet.rows());
        List<Map<String, String>> rows = new ArrayList<>();
        for (int r = 1; r < sheet.rows().size(); r++) {
            Map<Integer, String> cells = sheet.rows().get(r);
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

    /** 一次读入所有工作表（每个 Sheet 第 0 行都是表头，与单 Sheet 口径一致） */
    private static List<SheetRaw> readAllSheets(InputStream in) {
        Map<Integer, List<Map<Integer, String>>> bySheet = new LinkedHashMap<>();
        try {
            AnalysisEventListener<Map<Integer, String>> listener = new AnalysisEventListener<>() {
                @Override
                public void invoke(Map<Integer, String> row, AnalysisContext ctx) {
                    int no = ctx.readSheetHolder().getSheetNo();
                    bySheet.computeIfAbsent(no, k -> new ArrayList<>()).add(new LinkedHashMap<>(row));
                }

                @Override
                public void doAfterAllAnalysed(AnalysisContext ctx) {
                    // 全部读取完成后统一交给调用方
                }
            };
            cn.idev.excel.ExcelReader reader = FastExcel.read(in, listener).headRowNumber(0).build();
            List<cn.idev.excel.read.metadata.ReadSheet> sheetList = reader.excelExecutor().sheetList();
            for (cn.idev.excel.read.metadata.ReadSheet rs : sheetList) {
                rs.setHeadRowNumber(0);
                reader.read(rs);
            }
            reader.finish();
        } catch (ImportStructureException e) {
            throw e;
        } catch (Exception e) {
            throw new ImportStructureException(List.of(new RowError(1, "-", "文件无法解析为 Excel：" + e.getMessage())));
        }
        List<SheetRaw> sheets = new ArrayList<>();
        for (Map.Entry<Integer, List<Map<Integer, String>>> e : bySheet.entrySet()) {
            sheets.add(new SheetRaw(e.getKey(), "Sheet" + (e.getKey() + 1), e.getValue()));
        }
        return sheets;
    }
}
