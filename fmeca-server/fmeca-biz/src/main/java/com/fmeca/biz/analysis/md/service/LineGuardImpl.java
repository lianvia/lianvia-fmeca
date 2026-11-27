package com.fmeca.biz.analysis.md.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.md.entity.Workshop;
import com.fmeca.biz.analysis.md.mapper.WorkshopMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.seq.LineGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 产线校验实现（框架接口 {@link LineGuard} 的业务侧实现）。
 * 查询受工厂拦截器约束，天然只在本厂范围内校验。
 */
@Component
@RequiredArgsConstructor
public class LineGuardImpl implements LineGuard {

    private final WorkshopMapper workshopMapper;

    @Override
    public void assertLineEnabled(String scopeCode) {
        Workshop line = workshopMapper.selectOne(new LambdaQueryWrapper<Workshop>()
                .eq(Workshop::getNodeCode, scopeCode)
                .eq(Workshop::getNodeLevel, 1)
                .last("LIMIT 1"));
        if (line == null) {
            throw new BizException("LINE_NOT_FOUND", "产线不存在：" + scopeCode);
        }
        if (line.getEnabled() != null && line.getEnabled() == 0) {
            throw new BizException("LINE_DISABLED", "产线已停用，不能生成新编号：" + scopeCode);
        }
    }
}
