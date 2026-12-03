package com.fmeca.framework.validation;

import org.springframework.core.ResolvableType;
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
            if (!v.groups().contains(group) || !accepts(v, target)) {
                continue;
            }
            List<Violation> found = ((BizValidator<T>) v).validate(target, ctx);
            if (found != null) {
                all.addAll(found);
            }
        }
        return new ValidationResult(all);
    }

    /**
     * 目标类型过滤：多业务域共用注册器时，避免 RCM 校验被误投到 FMEA 校验器（反之亦然）。
     * 解析 {@code BizValidator<T>} 的泛型实参；解析不到（如代理类）则放行，保持向后兼容。
     */
    private static boolean accepts(BizValidator<?> validator, Object target) {
        if (target == null) {
            return false;
        }
        Class<?> handled = ResolvableType.forClass(validator.getClass())
                .as(BizValidator.class)
                .getGeneric(0)
                .resolve();
        return handled == null || handled.isInstance(target);
    }
}
