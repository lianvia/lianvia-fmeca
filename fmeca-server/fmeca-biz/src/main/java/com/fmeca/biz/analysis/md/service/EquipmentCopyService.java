package com.fmeca.biz.analysis.md.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.md.entity.Component;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.mapper.ComponentMapper;
import com.fmeca.biz.analysis.md.mapper.EquipmentMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * 设备复制（M1-07）：以现有设备为模板复制"主数据"，用于同型号批量建档。
 *
 * - 只复制设备档案 + 部件清单，**不复制 FMEA / RCM / 标准**（那属于模板套用，M6）；
 * - 新设备编号与全部部件编号重新生成（沿用同一产线前缀，序列只增不复用）；
 * - 名称自动加“-副本”后缀，提示用户按实际机台修改；
 * - 单机属性不复制：出厂序列号、EAM 编号、累计运行小时、确认人/确认日期；
 * - 全程一个事务：任一步失败整体回滚，不留半成品设备。
 */
@Service
@RequiredArgsConstructor
public class EquipmentCopyService {

    /** 名称后缀：明确提示这是一条待修改的复制件 */
    public static final String COPY_SUFFIX = "-副本";
    private static final int NAME_MAX = 100;

    private final EquipmentMapper equipmentMapper;
    private final ComponentMapper componentMapper;
    private final WorkshopService workshopService;
    private final NoGenerator noGenerator;

    @Audit(bizType = "EQ", action = "COPY")
    @Transactional(rollbackFor = Exception.class)
    public Equipment copy(Long sourceId) {
        Equipment src = equipmentMapper.selectById(sourceId);
        if (src == null) {
            throw new BizException("EQUIPMENT_NOT_FOUND", "设备不存在：" + sourceId);
        }
        if (src.getWorkshopId() == null) {
            throw new BizException("EQ_WORKSHOP_REQUIRED", "源设备未归属工位，无法复制：" + src.getEqNo());
        }
        // 先确认工位有效且能取到产线码，再动编号
        String lineCode = workshopService.lineCodeOfStation(src.getWorkshopId());

        Equipment eq = new Equipment();
        eq.setEqName(copyName(src.getEqName()));
        eq.setWorkshopId(src.getWorkshopId());
        eq.setManufacturer(src.getManufacturer());
        eq.setModelSpec(src.getModelSpec());
        eq.setLocation(src.getLocation());
        eq.setFunctionDesc(src.getFunctionDesc());
        eq.setPerfStd(src.getPerfStd());
        eq.setCriticality(src.getCriticality());
        eq.setRunSource(src.getRunSource());
        eq.setLoadCondition(src.getLoadCondition());
        eq.setEnvCondition(src.getEnvCondition());
        eq.setConsequenceDesc(src.getConsequenceDesc());
        eq.setSourceDoc(src.getSourceDoc());
        eq.setWalkthroughDate(src.getWalkthroughDate());
        eq.setTeam(src.getTeam());
        eq.setPreparedBy(src.getPreparedBy());
        eq.setDocVersion(src.getDocVersion());
        eq.setPreparedDate(src.getPreparedDate());
        eq.setReviewDate(src.getReviewDate());
        eq.setRemark(src.getRemark());
        // 复制件是一台新设备：投运日期默认取当天（批量补录请在复制后修改）
        eq.setCommissionDate(LocalDate.now());
        eq.setStatus("DRAFT");
        eq.setRev(0);
        eq.setDeleted(0);
        eq.setEqNo(noGenerator.next(SeqKey.EQ, lineCode));
        equipmentMapper.insert(eq);

        copyComponents(src.getId(), eq, lineCode);
        AuditContext.bizNo(eq.getEqNo());
        AuditContext.snapshotAfter(eq);
        return eq;
    }

    /** 部件全量复制：编号重排，位号沿用（同设备内唯一，复制到新设备不冲突） */
    private void copyComponents(Long sourceEquipmentId, Equipment target, String lineCode) {
        List<Component> sources = componentMapper.selectList(new LambdaQueryWrapper<Component>()
                .eq(Component::getEquipmentId, sourceEquipmentId)
                .orderByAsc(Component::getPositionNo, Component::getId));
        for (Component src : sources) {
            Component cmp = new Component();
            cmp.setEquipmentId(target.getId());
            cmp.setWorkshopId(target.getWorkshopId());
            cmp.setCmpCategory(src.getCmpCategory());
            cmp.setFunctionDesc(src.getFunctionDesc());
            cmp.setPerfStd(src.getPerfStd());
            cmp.setPositionNo(src.getPositionNo());
            cmp.setManufacturer(src.getManufacturer());
            cmp.setModelSpec(src.getModelSpec());
            cmp.setQuantity(src.getQuantity());
            cmp.setCriticality(src.getCriticality());
            cmp.setSpecialCond(src.getSpecialCond());
            cmp.setSourceDoc(src.getSourceDoc());
            cmp.setRemark(src.getRemark());
            cmp.setStatus("DRAFT");
            cmp.setRev(0);
            cmp.setDeleted(0);
            cmp.setCmpNo(noGenerator.next(SeqKey.CMP, lineCode));
            componentMapper.insert(cmp);
        }
    }

    /** 名称加后缀；超长时截断原名，保证总长不超过 100（DB 字段限制） */
    private String copyName(String sourceName) {
        String base = sourceName == null ? "" : sourceName.trim();
        int keep = NAME_MAX - COPY_SUFFIX.length();
        if (base.length() > keep) {
            base = base.substring(0, keep);
        }
        return base + COPY_SUFFIX;
    }
}
