package com.fmeca.biz.exchange.support;

import java.util.List;

/** 种子包提交结果（M5-05）：ADD_ONLY 只插入缺失；MERGE 插入缺失并更新已有 */
public record SeedPackResult(String mode, int inserted, int updated, List<TableResult> tables) {

    public record TableResult(String table, int inserted, int updated) {
    }
}
