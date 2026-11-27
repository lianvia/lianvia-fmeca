package com.fmeca.framework.validation;

import java.util.List;
import java.util.Set;

/**
 * 业务校验器（M2-03）。
 * 实现类标注 @Component 即自动注册到 {@link ValidatorRegistry}；
 * 同一个校验器可挂多个阶段，例如 SAVE + SUBMIT。
 */
public interface BizValidator<T> {

    /** 校验器名，必须与 02 文档 8.3 清单一致 */
    String name();

    /** 在哪些阶段执行 */
    Set<ValidatorGroup> groups();

    /** 返回全部违规项（可空列表），不要只抛第一个 */
    List<Violation> validate(T target, ValidatorContext ctx);
}
