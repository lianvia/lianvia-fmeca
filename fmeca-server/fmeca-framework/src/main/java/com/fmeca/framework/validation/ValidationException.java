package com.fmeca.framework.validation;

import java.util.List;

/**
 * 校验未通过：携带全部违规项，由全局异常处理器原样返回给前端。
 */
public class ValidationException extends RuntimeException {

    private final List<Violation> violations;

    public ValidationException(List<Violation> violations) {
        super("校验未通过：" + violations.size() + " 项");
        this.violations = List.copyOf(violations);
    }

    public List<Violation> getViolations() {
        return violations;
    }
}
