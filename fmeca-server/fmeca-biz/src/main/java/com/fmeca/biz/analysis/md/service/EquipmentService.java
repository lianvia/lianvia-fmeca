package com.fmeca.biz.analysis.md.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.mapper.FmRecordMapper;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.entity.MdSystem;
import com.fmeca.biz.analysis.md.entity.Workshop;
import com.fmeca.biz.analysis.md.mapper.EquipmentMapper;
import com.fmeca.biz.analysis.md.mapper.MdSystemMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 设备台账（M1-02）。
 *
 * - 编号 EQ-{产线码}-{3位} 由编号服务生成，任何入口都不接受人工指定；
 * - 投运日期必填（新设备 O≠1 校验的输入）；
 * - 变更所属工位不回溯编号（编号生成后即固定）。
 */
@Service
@RequiredArgsConstructor
public class EquipmentService {

    private static final Set<String> CRITICALITY = Set.of("HIGH", "MID", "LOW");
    private static final Set<String> STATUS = Set.of("DRAFT", "CONFIRMED", "DISABLED");

    private final EquipmentMapper equipmentMapper;
    private final WorkshopService workshopService;
    private final NoGenerator noGenerator;
    private final FmRecordMapper fmRecordMapper;
    private final MdSystemMapper systemMapper;

    /** 分页列表：按产线 / 工位 / 关键性 / 状态 / 关键字筛选 */
    public Page<Equipment> page(long current, long size, String lineCode, Long workshopId,
                                String criticality, String status, String keyword) {
        LambdaQueryWrapper<Equipment> qw = new LambdaQueryWrapper<>();
        if (lineCode != null && !lineCode.isBlank()) {
            qw.in(Equipment::getWorkshopId, workshopIdsOfLine(lineCode.trim().toUpperCase()));
        }
        if (workshopId != null) {
            qw.eq(Equipment::getWorkshopId, workshopId);
        }
        if (criticality != null && !criticality.isBlank()) {
            qw.eq(Equipment::getCriticality, criticality);
        }
        if (status != null && !status.isBlank()) {
            qw.eq(Equipment::getStatus, status);
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            qw.and(w -> w.like(Equipment::getEqNo, k).or().like(Equipment::getEqName, k));
        }
        qw.orderByDesc(Equipment::getId);
        return equipmentMapper.selectPage(new Page<>(current, size), qw);
    }

    public Equipment get(Long id) {
        Equipment eq = equipmentMapper.selectById(id);
        if (eq == null) {
            throw new BizException("EQUIPMENT_NOT_FOUND", "设备不存在：" + id);
        }
        return eq;
    }

    @Audit(bizType = "EQ", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public Equipment create(Equipment input) {
        return doCreate(input, null);
    }

    /**
     * 导入通道（M5-01）：与 create 同一套校验与默认值。
     * 差异仅在编号：存量 Excel 的编号必须原样保留（追溯链要求），为空时才走编号服务生成。
     */
    public Equipment createImported(Equipment input, String forcedEqNo) {
        return doCreate(input, forcedEqNo);
    }

    private Equipment doCreate(Equipment input, String forcedEqNo) {
        String name = requireText(input.getEqName(), "设备名称", 100);
        String functionDesc = requireText(input.getFunctionDesc(), "设备功能", 0);
        String perfStd = requireText(input.getPerfStd(), "性能标准", 0);
        String sourceDoc = requireText(input.getSourceDoc(), "资料来源", 0);
        if (input.getCommissionDate() == null) {
            throw new BizException("EQ_COMMISSION_DATE_REQUIRED", "投运日期不能为空（用于新设备 O≠1 校验）");
        }
        if (input.getWorkshopId() == null) {
            throw new BizException("EQ_WORKSHOP_REQUIRED", "设备必须选择所属工位");
        }
        String criticality = input.getCriticality() == null ? "MID" : input.getCriticality();
        if (!CRITICALITY.contains(criticality)) {
            throw new BizException("EQ_CRITICALITY_INVALID", "关键性只能是 HIGH / MID / LOW");
        }
        String lineCode = workshopService.lineCodeOfStation(input.getWorkshopId());

        Equipment eq = new Equipment();
        eq.setEqName(name);
        eq.setFunctionDesc(functionDesc.trim());
        eq.setPerfStd(perfStd);
        eq.setSourceDoc(sourceDoc);
        eq.setCommissionDate(input.getCommissionDate());
        eq.setWorkshopId(input.getWorkshopId());
        eq.setManufacturer(input.getManufacturer());
        eq.setModelSpec(input.getModelSpec());
        eq.setSerialNo(input.getSerialNo());
        eq.setLocation(input.getLocation());
        eq.setCriticality(criticality);
        eq.setRunHours(input.getRunHours());
        eq.setRunSource(input.getRunSource() == null ? "MANUAL" : input.getRunSource());
        eq.setLoadCondition(input.getLoadCondition());
        eq.setEnvCondition(input.getEnvCondition());
        eq.setConsequenceDesc(input.getConsequenceDesc());
        eq.setWalkthroughDate(input.getWalkthroughDate());
        eq.setTeam(input.getTeam());
        eq.setPreparedBy(input.getPreparedBy());
        eq.setDocVersion(input.getDocVersion());
        eq.setPreparedDate(input.getPreparedDate());
        eq.setReviewDate(input.getReviewDate());
        eq.setEamEqNo(input.getEamEqNo());
        eq.setRemark(input.getRemark());
        eq.setStatus("DRAFT");
        eq.setRev(0);
        eq.setDeleted(0);
        // 编号在任何校验之后生成，避免"校验失败也吃掉号"；
        // 导入通道优先保留 Excel 原编号（唯一性兜底校验）
        eq.setEqNo(forcedEqNo == null || forcedEqNo.isBlank()
                ? noGenerator.next(SeqKey.EQ, lineCode)
                : assertEqNoUnique(forcedEqNo.trim()));
        equipmentMapper.insert(eq);
        AuditContext.bizNo(eq.getEqNo());
        return eq;
    }

    /** 编号不可改；改所属工位不回溯编号 */
    @Audit(bizType = "EQ", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public Equipment update(Long id, Equipment input) {
        Equipment old = get(id);
        if (input.getEqNo() != null && !input.getEqNo().isBlank()
                && !input.getEqNo().trim().equals(old.getEqNo())) {
            throw new BizException("EQ_NO_IMMUTABLE", "设备编号不允许修改：" + old.getEqNo());
        }
        if (input.getWorkshopId() != null && !input.getWorkshopId().equals(old.getWorkshopId())) {
            // 仅校验目标工位有效，编号保持原值
            workshopService.lineCodeOfStation(input.getWorkshopId());
        }
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getEqNo());

        old.setEqName(requireText(input.getEqName(), "设备名称", 100));
        old.setFunctionDesc(requireText(input.getFunctionDesc(), "设备功能", 0).trim());
        old.setPerfStd(requireText(input.getPerfStd(), "性能标准", 0));
        old.setSourceDoc(requireText(input.getSourceDoc(), "资料来源", 0));
        if (input.getCommissionDate() == null) {
            throw new BizException("EQ_COMMISSION_DATE_REQUIRED", "投运日期不能为空（用于新设备 O≠1 校验）");
        }
        old.setCommissionDate(input.getCommissionDate());
        if (input.getWorkshopId() != null) {
            old.setWorkshopId(input.getWorkshopId());
        }
        if (input.getCriticality() != null) {
            if (!CRITICALITY.contains(input.getCriticality())) {
                throw new BizException("EQ_CRITICALITY_INVALID", "关键性只能是 HIGH / MID / LOW");
            }
            old.setCriticality(input.getCriticality());
        }
        if (input.getStatus() != null && !input.getStatus().isBlank()) {
            if (!STATUS.contains(input.getStatus())) {
                throw new BizException("EQ_STATUS_INVALID", "状态只能是 DRAFT / CONFIRMED / DISABLED");
            }
            old.setStatus(input.getStatus());
        }
        old.setManufacturer(input.getManufacturer());
        old.setModelSpec(input.getModelSpec());
        old.setSerialNo(input.getSerialNo());
        old.setLocation(input.getLocation());
        old.setRunHours(input.getRunHours());
        if (input.getRunSource() != null) {
            old.setRunSource(input.getRunSource());
        }
        old.setLoadCondition(input.getLoadCondition());
        old.setEnvCondition(input.getEnvCondition());
        old.setConsequenceDesc(input.getConsequenceDesc());
        old.setWalkthroughDate(input.getWalkthroughDate());
        old.setTeam(input.getTeam());
        old.setPreparedBy(input.getPreparedBy());
        old.setDocVersion(input.getDocVersion());
        old.setPreparedDate(input.getPreparedDate());
        old.setReviewDate(input.getReviewDate());
        old.setEamEqNo(input.getEamEqNo());
        old.setRemark(input.getRemark());

        equipmentMapper.updateById(old);
        return old;
    }

    @Audit(bizType = "EQ", action = "DELETE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Equipment old = get(id);
        Long fmeaCount = fmRecordMapper.selectCount(new LambdaQueryWrapper<FmRecord>()
                .eq(FmRecord::getEquipmentId, id));
        if (fmeaCount > 0) {
            throw new BizException("EQ_HAS_FMEA",
                    "设备「" + old.getEqName() + "」下存在 " + fmeaCount + " 条 FMEA 记录，禁止删除；"
                            + "请先在 BOM 页删除对应系统/元件（会级联移除 FMEA），或走设备停用流程");
        }
        Long sysCount = systemMapper.selectCount(new LambdaQueryWrapper<MdSystem>()
                .eq(MdSystem::getEquipmentId, id));
        if (sysCount > 0) {
            throw new BizException("EQ_HAS_BOM",
                    "设备「" + old.getEqName() + "」下还有 " + sysCount + " 个系统（BOM），请先删除后再删除设备");
        }
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getEqNo());
        equipmentMapper.deleteById(id);
    }

    // ------------------------------------------------------------------

    /** 产线及其下所有系统/工位的 id（列表按产线筛选时用） */
    private List<Long> workshopIdsOfLine(String lineCode) {
        Workshop line = workshopService.lines(false).stream()
                .filter(w -> lineCode.equals(w.getNodeCode()))
                .findFirst()
                .orElseThrow(() -> new BizException("LINE_NOT_FOUND", "产线不存在：" + lineCode));
        return new ArrayList<>(workshopService.treeIds(line.getId()));
    }

    /** 导入通道兜底：编号保留时校验厂内唯一（预检已查，此处防并发/脏数据） */
    private String assertEqNoUnique(String eqNo) {
        Long dup = equipmentMapper.selectCount(new LambdaQueryWrapper<Equipment>()
                .eq(Equipment::getEqNo, eqNo));
        if (dup != null && dup > 0) {
            throw new BizException("EQ_NO_DUPLICATE", "设备编号已存在：" + eqNo);
        }
        return eqNo;
    }

    private String requireText(String value, String label, int maxLen) {
        String v = value == null ? "" : value;
        if (v.isBlank()) {
            throw new BizException("EQ_FIELD_REQUIRED", label + "不能为空");
        }
        if (maxLen > 0 && v.trim().length() > maxLen) {
            throw new BizException("EQ_FIELD_TOO_LONG", label + "不能超过 " + maxLen + " 字");
        }
        return v;
    }
}
