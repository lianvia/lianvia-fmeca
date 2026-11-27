package com.fmeca.framework.validation;

import java.util.List;

/** 一次校验的结果：全部违规项 + 是否被阻止 */
public record ValidationResult(List<Violation> violations) {

    public ValidationResult {
        violations = violations == null ? List.of() : List.copyOf(violations);
    }

    public boolean blocked() {
        return violations.stream().anyMatch(v -> v.action() == Violation.Action.BLOCK);
    }

    public List<Violation> blocking() {
        return violations.stream().filter(v -> v.action() == Violation.Action.BLOCK).toList();
    }
}
