package com.fmeca.biz.exchange.support;

import java.util.List;
import java.util.Map;

/**
 * 表格解析结果：表头已通过结构校验，每行按"中文列头→单元格文本"展开。
 * 空行已剔除；数值单元格的字符串形态由调用方按列解析。
 */
public record SheetData(List<String> headers, List<Map<String, String>> rows) {

    public String cell(Map<String, String> row, String header) {
        String v = row.get(header);
        return v == null ? "" : v.trim();
    }
}
