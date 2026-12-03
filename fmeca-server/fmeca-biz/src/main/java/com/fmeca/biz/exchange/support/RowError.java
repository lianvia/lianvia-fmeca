package com.fmeca.biz.exchange.support;

/**
 * 导入行级错误（M5-01）：行号从 1 起（含表头行），列名用 Excel 中文列头。
 */
public record RowError(int row, String column, String reason) {
}
