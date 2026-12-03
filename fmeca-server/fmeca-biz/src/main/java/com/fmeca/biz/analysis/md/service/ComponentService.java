package com.fmeca.biz.analysis.md.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.md.entity.Component;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.mapper.ComponentMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * 部件台账（M1-03）。
 *
 * - 编号 CMP-{产线码}-{3位}：产线在创建时继承所属设备，此后不随设备调线回溯；
 * - 位号（position_no）同设备内唯一；
 * - 编号不允许人工指定或修改。
 */
@Service
@RequiredArgsConstructor
public class ComponentService {

    private static final Set<String> CRITICALITY = Set.of("HIGH", "MID", "LOW");
    private static final Set<String> STATUS = Set.of("DRAFT", "CONFIRMED", "DISABLED");

    private final ComponentMapper componentMapper;
    private final EquipmentService equipmentService;
    private final WorkshopService workshopService;
    private final NoGenerator noGenerator;

    /** 设备下的部件清单（按位号排序） */
    public List<Component> list(Long equipmentId, String keyword) {
        if (equipmentId == null) {
            throw new BizException("CMP_EQUIPMENT_REQUIRED", "请指定设备");
        }
        LambdaQueryWrapper<Component> qw = new LambdaQueryWrapper<Component>()
                .eq(Component::getEquipmentId, equipmentId);
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            qw.and(w -> w.like(Component::getCmpNo, k)
                    .or().like(Component::getPositionNo, k)
                    .or().like(Component::getCmpCategory, k));
        }
        qw.orderByAsc(Component::getPositionNo, Component::getId);
        return componentMapper.selectList(qw);
    }

    public Component get(Long id) {
        Component cmp = componentMapper.selectById(id);
        if (cmp == null) {
            throw new BizException("COMPONENT_NOT_FOUND", "部件不存在：" + id);
        }
        return cmp;
    }

    @Audit(bizType = "CMP", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public Component create(Component input) {
        return doCreate(input, null);
    }

    /**
     * 导入通道（M5-01）：与 create 同一套校验；存量 Excel 部件编号原样保留，空则生成。
     */
    public Component createImported(Component input, String forcedCmpNo) {
        return doCreate(input, forcedCmpNo);
    }

    private Component doCreate(Component input, String forcedCmpNo) {
        if (input.getEquipmentId() == null) {
            throw new BizException("CMP_EQUIPMENT_REQUIRED", "部件必须挂在设备下");
        }
        Equipment equipment = equipmentService.get(input.getEquipmentId());
        if (equipment.getWorkshopId() == null) {
            throw new BizException("CMP_EQUIPMENT_NO_WORKSHOP", "设备未归属工位，无法确定产线：" + equipment.getEqNo());
        }
        String functionDesc = requireText(input.getFunctionDesc(), "部件功能", 0);
        String perfStd = requireText(input.getPerfStd(), "性能标准", 0);
        String positionNo = requireText(input.getPositionNo(), "位号/安装位置", 100);
        String sourceDoc = requireText(input.getSourceDoc(), "资料来源", 0);
        String criticality = input.getCriticality() == null ? "MID" : input.getCriticality();
        if (!CRITICALITY.contains(criticality)) {
            throw new BizException("CMP_CRITICALITY_INVALID", "关键性只能是 HIGH / MID / LOW");
        }
        assertPositionUnique(input.getEquipmentId(), positionNo.trim(), null);

        Component cmp = new Component();
        cmp.setEquipmentId(equipment.getId());
        cmp.setWorkshopId(equipment.getWorkshopId());
        cmp.setCmpCategory(input.getCmpCategory());
        cmp.setFunctionDesc(functionDesc.trim());
        cmp.setPerfStd(perfStd);
        cmp.setPositionNo(positionNo.trim());
        cmp.setManufacturer(input.getManufacturer());
        cmp.setModelSpec(input.getModelSpec());
        cmp.setQuantity(input.getQuantity() == null ? 1 : input.getQuantity());
        cmp.setCriticality(criticality);
        cmp.setRunHours(input.getRunHours());
        cmp.setSpecialCond(input.getSpecialCond());
        cmp.setSourceDoc(sourceDoc);
        cmp.setRemark(input.getRemark());
        cmp.setStatus("DRAFT");
        cmp.setRev(0);
        cmp.setDeleted(0);
        // 产线继承自设备当前归属；编号生成后固定，设备调线不回溯；
        // 导入通道优先保留 Excel 原编号（唯一性兜底校验）
        String lineCode = workshopService.lineCodeOfStation(equipment.getWorkshopId());
        cmp.setCmpNo(forcedCmpNo == null || forcedCmpNo.isBlank()
                ? noGenerator.next(SeqKey.CMP, lineCode)
                : assertCmpNoUnique(forcedCmpNo.trim()));
        componentMapper.insert(cmp);
        AuditContext.bizNo(cmp.getCmpNo());
        return cmp;
    }

    @Audit(bizType = "CMP", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public Component update(Long id, Component input) {
        Component old = get(id);
        if (input.getCmpNo() != null && !input.getCmpNo().isBlank()
                && !input.getCmpNo().trim().equals(old.getCmpNo())) {
            throw new BizException("CMP_NO_IMMUTABLE", "部件编号不允许修改：" + old.getCmpNo());
        }
        if (input.getEquipmentId() != null && !input.getEquipmentId().equals(old.getEquipmentId())) {
            throw new BizException("CMP_EQUIPMENT_IMMUTABLE", "部件不允许改挂其它设备，请在新设备下新建");
        }
        String positionNo = requireText(input.getPositionNo(), "位号/安装位置", 100).trim();
        assertPositionUnique(old.getEquipmentId(), positionNo, id);
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getCmpNo());

        old.setPositionNo(positionNo);
        old.setCmpCategory(input.getCmpCategory());
        old.setFunctionDesc(requireText(input.getFunctionDesc(), "部件功能", 0).trim());
        old.setPerfStd(requireText(input.getPerfStd(), "性能标准", 0));
        old.setSourceDoc(requireText(input.getSourceDoc(), "资料来源", 0));
        if (input.getCriticality() != null) {
            if (!CRITICALITY.contains(input.getCriticality())) {
                throw new BizException("CMP_CRITICALITY_INVALID", "关键性只能是 HIGH / MID / LOW");
            }
            old.setCriticality(input.getCriticality());
        }
        if (input.getStatus() != null && !input.getStatus().isBlank()) {
            if (!STATUS.contains(input.getStatus())) {
                throw new BizException("CMP_STATUS_INVALID", "状态只能是 DRAFT / CONFIRMED / DISABLED");
            }
            old.setStatus(input.getStatus());
        }
        old.setManufacturer(input.getManufacturer());
        old.setModelSpec(input.getModelSpec());
        old.setQuantity(input.getQuantity() == null ? old.getQuantity() : input.getQuantity());
        old.setRunHours(input.getRunHours());
        old.setSpecialCond(input.getSpecialCond());
        old.setRemark(input.getRemark());

        componentMapper.updateById(old);
        return old;
    }

    @Audit(bizType = "CMP", action = "DELETE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Component old = get(id);
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getCmpNo());
        componentMapper.deleteById(id);
    }

    // ------------------------------------------------------------------

    /** 导入通道兜底：编号保留时校验厂内唯一（预检已查，此处防并发/脏数据） */
    private String assertCmpNoUnique(String cmpNo) {
        Long dup = componentMapper.selectCount(new LambdaQueryWrapper<Component>()
                .eq(Component::getCmpNo, cmpNo));
        if (dup != null && dup > 0) {
            throw new BizException("CMP_NO_DUPLICATE", "部件编号已存在：" + cmpNo);
        }
        return cmpNo;
    }

    private void assertPositionUnique(Long equipmentId, String positionNo, Long excludeId) {
        LambdaQueryWrapper<Component> qw = new LambdaQueryWrapper<Component>()
                .eq(Component::getEquipmentId, equipmentId)
                .eq(Component::getPositionNo, positionNo);
        if (excludeId != null) {
            qw.ne(Component::getId, excludeId);
        }
        Long count = componentMapper.selectCount(qw);
        if (count != null && count > 0) {
            throw new BizException("CMP_POSITION_DUPLICATE",
                    "该设备下位号已存在：" + positionNo + "，同一设备内位号不能重复");
        }
    }

    private String requireText(String value, String label, int maxLen) {
        String v = value == null ? "" : value;
        if (v.isBlank()) {
            throw new BizException("CMP_FIELD_REQUIRED", label + "不能为空");
        }
        if (maxLen > 0 && v.trim().length() > maxLen) {
            throw new BizException("CMP_FIELD_TOO_LONG", label + "不能超过 " + maxLen + " 字");
        }
        return v;
    }
}
