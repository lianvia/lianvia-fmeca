package com.fmeca.biz.exchange.support;

import java.util.List;
import java.util.Map;

/**
 * 预检结果（M5-01）：不落库，errors 非空即存在未通过行。
 * previewRows 取前 {@link #PREVIEW_LIMIT} 行供向导展示。
 */
public record ImportPreview(String sheet, String sheetLabel, int totalRows, int validRows,
                            List<RowError> errors, List<Map<String, String>> previewRows) {

    public static final int PREVIEW_LIMIT = 50;
}
