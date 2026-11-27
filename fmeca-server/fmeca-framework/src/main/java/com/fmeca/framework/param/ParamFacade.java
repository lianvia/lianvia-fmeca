package com.fmeca.framework.param;

import com.fmeca.framework.factory.FactoryContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 业务参数门面：阈值等配置统一从这里取，禁止硬编码。
 * 取值顺序：工厂级（当前工厂）→ 全局默认（factory_id=0）。
 */
@Component
@RequiredArgsConstructor
public class ParamFacade {

    private final SysParamMapper sysParamMapper;

    /** 原始 JSON 文本（如 200、true、"X"）；取不到返回 null */
    public String raw(String paramKey) {
        Long factoryId = FactoryContext.get();
        return sysParamMapper.selectValue(paramKey, factoryId == null ? 0L : factoryId);
    }

    /** 数值参数；取不到或非数字时抛错，避免静默使用错误阈值 */
    public BigDecimal decimal(String paramKey) {
        String raw = raw(paramKey);
        if (raw == null) {
            throw new IllegalStateException("缺少业务参数：" + paramKey);
        }
        try {
            return new BigDecimal(raw.replace("\"", "").trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException("业务参数不是数字：" + paramKey + "=" + raw);
        }
    }

    public int intValue(String paramKey) {
        return decimal(paramKey).intValueExact();
    }
}
