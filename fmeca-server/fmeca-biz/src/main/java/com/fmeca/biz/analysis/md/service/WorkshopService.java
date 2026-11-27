package com.fmeca.biz.analysis.md.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.md.entity.Workshop;
import com.fmeca.biz.analysis.md.mapper.WorkshopMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 产线/系统/工位最小服务（M0-05 用于验证 factory_id 行级隔离）。
 * 注意：本类不含任何 factory_id 条件，隔离由 TenantLineInnerInterceptor 统一注入。
 */
@Service
@RequiredArgsConstructor
public class WorkshopService {

    private final WorkshopMapper workshopMapper;

    public List<Workshop> list() {
        return workshopMapper.selectList(new LambdaQueryWrapper<Workshop>()
                .orderByAsc(Workshop::getId));
    }

    @Transactional(rollbackFor = Exception.class)
    public Workshop create(Workshop input) {
        input.setId(null);
        input.setRev(0);
        input.setDeleted(0);
        if (input.getParentId() == null) {
            input.setParentId(0L);
        }
        if (input.getSortNo() == null) {
            input.setSortNo(0);
        }
        if (input.getEnabled() == null) {
            input.setEnabled(1);
        }
        // factoryId 由租户拦截器写入
        workshopMapper.insert(input);
        return input;
    }
}
