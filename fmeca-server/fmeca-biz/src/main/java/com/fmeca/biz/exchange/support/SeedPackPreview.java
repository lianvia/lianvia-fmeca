package com.fmeca.biz.exchange.support;

import java.util.List;

/** 种子包预检结果（M5-05）：每表 新增/修改/未变 三类计数与明细 */
public record SeedPackPreview(int totalRows, List<TableDiff> tables) {

    public record TableDiff(String table, int added, int updated, int unchanged, List<String> actions) {
    }
}
