package com.fmeca.framework.validation;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 校验器注册与执行器（M2-03）。
 * Spring 会把所有 {@link BizValidator} 实现注入到构造器，无需手工登记；
 * 执行时按阶段过滤，并且一次性收集全部违规项（不在第一条就中断）。
 */
@Component
public class ValidatorRegistry {

    private final List<BizValidator<?>> validators;

    public ValidatorRegistry(List<BizValidator<?>> validators) {
        this.validators = validators == null ? List.of() : List.copyOf(validators);
    }

    /** 已注册的校验器名（启动自检/排障用） */
    public List<String> names() {
        return validators.stream().map(BizValidator::name).toList();
    }

    @SuppressWarnings("unchecked")
    public <T> ValidationResult validate(ValidatorGroup group, T target, ValidatorContext ctx) {
        List<Violation> all = new ArrayList<>();
        for (BizValidator<?> v : validators) {
            if (v.groups().contains(group)) {
                List<Violation> found = ((BizValidator<T>) v).validate(target, ctx);
                if (found != null) {
                    all.addAll(found);
                }
            }
        }
        return new ValidationResult(all);
    }
}
