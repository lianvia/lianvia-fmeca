package com.fmeca.framework.sys.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.factory.FactoryContext;
import com.fmeca.framework.sys.domain.SysDictFactory;
import com.fmeca.framework.sys.facade.DictFacade;
import com.fmeca.framework.sys.facade.UserFacade;
import com.fmeca.framework.sys.mapper.SysDictFactoryMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 工厂级字典覆盖维护（M0-08）。
 * 只在当前工厂内生效；保存/删除后立即刷新字典缓存。
 */
@Service
@RequiredArgsConstructor
public class DictOverrideService {

    private final SysDictFactoryMapper dictFactoryMapper;
    private final DictFacade dictFacade;
    private final UserFacade userFacade;

    public List<SysDictFactory> list(String dictType) {
        Long factoryId = FactoryContext.require();
        return dictFactoryMapper.selectList(new LambdaQueryWrapper<SysDictFactory>()
                .eq(SysDictFactory::getFactoryId, factoryId)
                .eq(dictType != null && !dictType.isBlank(), SysDictFactory::getDictType, dictType)
                .orderByAsc(SysDictFactory::getDictType)
                .orderByAsc(SysDictFactory::getSortNo));
    }

    /** 新增或更新（按 factory + dictType + itemValue 唯一） */
    @Audit(bizType = "DICT_OVERRIDE", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public SysDictFactory save(SysDictFactory input) {
        validate(input);
        Long factoryId = FactoryContext.require();

        // 唯一键含已逻辑删除的行，故先查"含删除"，再走单条 upsert（冲突时复活）
        SysDictFactory exists = dictFactoryMapper.selectIncludingDeleted(
                factoryId, input.getDictType(), input.getItemValue());
        if (exists != null) {
            AuditContext.snapshotBefore(exists);
        }

        dictFactoryMapper.upsert(factoryId, input.getDictType(), input.getItemValue(), input.getItemLabel(),
                input.getSortNo() == null ? 0 : input.getSortNo(),
                input.getEnabled() == null ? 1 : input.getEnabled(),
                input.getRemark(), currentUserId());

        dictFacade.refresh();
        return dictFactoryMapper.selectIncludingDeleted(factoryId, input.getDictType(), input.getItemValue());
    }

    @Audit(bizType = "DICT_OVERRIDE", action = "DELETE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Long factoryId = FactoryContext.require();
        SysDictFactory row = dictFactoryMapper.selectById(id);
        if (row == null || !factoryId.equals(row.getFactoryId())) {
            throw new BizException("DICT_OVERRIDE_NOT_FOUND", "覆盖项不存在：" + id);
        }
        AuditContext.snapshotBefore(row);
        dictFactoryMapper.deleteById(id);
        dictFacade.refresh();
    }

    /** 操作人 id；无登录态时退回 0（created_by/updated_by 为 NOT NULL） */
    private Long currentUserId() {
        Long uid = userFacade.currentUserId();
        return uid == null ? 0L : uid;
    }

    private void validate(SysDictFactory input) {
        if (input.getDictType() == null || input.getDictType().isBlank()) {
            throw new BizException("DICT_TYPE_REQUIRED", "字典类型不能为空");
        }
        if (input.getItemValue() == null || input.getItemValue().isBlank()) {
            throw new BizException("DICT_VALUE_REQUIRED", "字典键值（短码）不能为空");
        }
        if (input.getItemLabel() == null || input.getItemLabel().isBlank()) {
            throw new BizException("DICT_LABEL_REQUIRED", "显示名不能为空");
        }
    }
}
