package com.fmeca.biz.exchange.support;

import java.util.List;

/**
 * 结构级失败（表头与预期不符）：不进入逐行预检，直接以单条错误返回。
 */
public class ImportStructureException extends RuntimeException {

    private final transient List<RowError> errors;

    public ImportStructureException(List<RowError> errors) {
        super("表头结构不符：" + errors.stream().map(RowError::reason).toList());
        this.errors = errors;
    }

    public List<RowError> errors() {
        return errors;
    }
}
