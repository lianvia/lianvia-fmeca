package com.fmeca.biz.exchange.support;

import java.util.List;

/**
 * 提交结果（M5-01）。幂等三策略 FR-11.5：
 * UPDATE=已有则更新、缺失则新增；SKIP=已有则跳过、缺失则新增；CREATE=已有则报冲突。
 * onlyPassed=true 时校验失败行不计入写入；false 时任一行失败则整批零写入。
 */
public record ImportCommitResult(String sheet, int inserted, int updated, int skipped, int failed,
                                 List<RowError> errors, boolean rolledBack) {
}
