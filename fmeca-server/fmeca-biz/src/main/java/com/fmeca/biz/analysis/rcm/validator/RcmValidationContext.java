package com.fmeca.biz.analysis.rcm.validator;

import com.fmeca.framework.validation.ValidatorContext;

/**
 * RCM 校验上下文：携带跨表校验所需的源 FMEA 快照信息。
 *
 * @param sourceFmeaD 源 FMEA 的 D（探测度），HiddenFunctionD8 据此判断隐蔽功能 D≥8；
 *                    取不到时为 null（校验器按"无法核实"处理，不误放行）
 */
public record RcmValidationContext(Integer sourceFmeaD) implements ValidatorContext {
}
