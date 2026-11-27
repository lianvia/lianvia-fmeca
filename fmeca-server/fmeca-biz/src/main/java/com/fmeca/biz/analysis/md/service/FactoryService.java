package com.fmeca.biz.analysis.md.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.md.entity.Factory;
import com.fmeca.biz.analysis.md.mapper.FactoryMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 工厂基础 CRUD（md_factory 为全局表，不参与工厂隔离） */
@Service
@RequiredArgsConstructor
public class FactoryService {

    private final FactoryMapper factoryMapper;

    public List<Factory> list() {
        return factoryMapper.selectList(new LambdaQueryWrapper<Factory>()
                .orderByAsc(Factory::getId));
    }

    public Factory get(Long id) {
        Factory f = factoryMapper.selectById(id);
        if (f == null) {
            throw new BizException("FACTORY_NOT_FOUND", "工厂不存在：" + id);
        }
        return f;
    }

    @Audit(bizType = "FACTORY", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public Factory create(Factory input) {
        if (input.getFactoryCode() == null || input.getFactoryCode().isBlank()) {
            throw new BizException("FACTORY_CODE_REQUIRED", "工厂编码不能为空");
        }
        Long exists = factoryMapper.selectCount(new LambdaQueryWrapper<Factory>()
                .eq(Factory::getFactoryCode, input.getFactoryCode()));
        if (exists != null && exists > 0) {
            throw new BizException("FACTORY_CODE_DUPLICATE", "工厂编码已存在：" + input.getFactoryCode());
        }
        input.setId(null);
        input.setRev(0);
        input.setDeleted(0);
        if (input.getEnabled() == null) {
            input.setEnabled(1);
        }
        factoryMapper.insert(input);
        AuditContext.bizNo(input.getFactoryCode());
        return input;
    }

    @Audit(bizType = "FACTORY", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public Factory update(Long id, Factory input) {
        Factory old = get(id);
        // 审计：在字段被覆盖前记录快照，切面据此做差集
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getFactoryCode());
        old.setFactoryName(input.getFactoryName());
        old.setShortName(input.getShortName());
        old.setContact(input.getContact());
        old.setRemark(input.getRemark());
        if (input.getEnabled() != null) {
            old.setEnabled(input.getEnabled());
        }
        factoryMapper.updateById(old);
        return old;
    }

    @Audit(bizType = "FACTORY", action = "DELETE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Factory old = get(id);
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getFactoryCode());
        factoryMapper.deleteById(id);
    }
}
