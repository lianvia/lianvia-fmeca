package com.fmeca.framework.seq;

import com.fmeca.common.exception.BizException;
import com.fmeca.framework.factory.FactoryContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 编号生成器（M0-06）。
 *
 * 必须在调用方已开启的事务内执行（Propagation.MANDATORY）：
 * 编号与业务单据要同一事务提交，避免"号被吃掉但单据没落库"。
 */
@Service
@RequiredArgsConstructor
public class NoGenerator {

    private final SysSeqMapper sysSeqMapper;
    private final LineGuard lineGuard;

    /**
     * 取下一个编号。
     * LINE 模式：EQ-PK1-001；GLOBAL 模式：FM-001。
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public String next(SeqKey key, String scopeCode) {
        Long factoryId = FactoryContext.require();

        String scope = "";
        if (key.getMode() == SeqMode.LINE) {
            if (scopeCode == null || scopeCode.isBlank()) {
                throw new BizException("SEQ_SCOPE_REQUIRED", key.name() + " 编号必须指定产线编码");
            }
            scope = scopeCode.trim();
            lineGuard.assertLineEnabled(scope);
        }

        sysSeqMapper.nextValue(factoryId, key.name(), scope, key.getPrefix(), key.getWidth());
        long value = sysSeqMapper.currentValue(factoryId, key.name(), scope);
        if (value <= 0) {
            throw new IllegalStateException("取号失败：current_value=" + value
                    + ", key=" + key + ", scope=" + scope);
        }
        return format(key, scope, value);
    }

    private String format(SeqKey key, String scope, long value) {
        String padded = String.format("%0" + key.getWidth() + "d", value);
        return scope.isEmpty()
                ? key.getPrefix() + "-" + padded
                : key.getPrefix() + "-" + scope + "-" + padded;
    }
}
