package com.fmeca.biz.analysis.md.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.mapper.FmRecordMapper;
import com.fmeca.biz.analysis.fm.service.FmRecordService;
import com.fmeca.biz.analysis.rcm.service.RcmDecisionService;
import com.fmeca.biz.analysis.md.entity.Component;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.entity.MdSystem;
import com.fmeca.biz.analysis.md.mapper.ComponentMapper;
import com.fmeca.biz.analysis.md.mapper.MdSystemMapper;
import com.fmeca.biz.support.tpl.entity.TplFmea;
import com.fmeca.biz.support.tpl.entity.TplPackage;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 设备 BOM 拆解（评审 v3.0 UI 设计 · B2）。
 *
 * 主流程：设备 → 添加系统（内置模板自动关联推荐元件 / 自定义）
 *       → 添加元件（元件库选择 / 自定义）→ 自动带出默认 FMEA + RCM 建议。
 *
 * - 元件从元件库套用时，为 tpl_fmea 每条失效模式生成一条草稿 FmRecord
 *   （复用 FmRecordService.create，编号 / 风险计算 / 评分记录与手工录入完全一致）；
 * - 带出的是"默认值"，状态 DRAFT，现场必须逐行复核调整（ScoreBasisRequired 等校验不豁免）；
 * - 删除系统 / 元件级联逻辑删除其 FMEA（软删除 + 审计日志）。
 */
@Service
@RequiredArgsConstructor
public class BomService {

    private final MdSystemMapper systemMapper;
    private final ComponentMapper componentMapper;
    private final FmRecordMapper fmRecordMapper;
    private final FmRecordService fmRecordService;
    private final EquipmentService equipmentService;
    private final WorkshopService workshopService;
    private final BomTemplateService bomTemplateService;
    private final RcmDecisionService rcmDecisionService;
    private final NoGenerator noGenerator;

    /** BOM 树节点：系统 + 其下元件（含每元件 FMEA 条数） */
    public record SystemNode(Long id, String sysName, String tplKey, Integer sortNo,
                             List<ComponentNode> comps) {}

    public record ComponentNode(Component cmp, String libCategory, int fmeaCount,
                                List<FmRecord> fmeaList) {}

    /** 删除汇总（供前端确认弹窗与操作反馈） */
    public record DeleteResult(int components, int fmeaRecords) {}

    // ---------------------------------------------------------------- 查询

    /** 某设备的 BOM 树：系统 → 元件（含元件库类别、FMEA 条数与明细） */
    public List<SystemNode> bomTree(Long equipmentId) {
        equipmentService.get(equipmentId);
        List<MdSystem> systems = systemMapper.selectList(new LambdaQueryWrapper<MdSystem>()
                .eq(MdSystem::getEquipmentId, equipmentId)
                .orderByAsc(MdSystem::getSortNo, MdSystem::getId));
        List<Component> comps = componentMapper.selectList(new LambdaQueryWrapper<Component>()
                .eq(Component::getEquipmentId, equipmentId)
                .isNotNull(Component::getSystemId)
                .orderByAsc(Component::getId));
        Map<Long, Integer> fmeaCounts = fmeaCountByComponent(equipmentId);

        List<SystemNode> nodes = new ArrayList<>();
        for (MdSystem sys : systems) {
            List<ComponentNode> children = new ArrayList<>();
            for (Component c : comps) {
                if (!sys.getId().equals(c.getSystemId())) {
                    continue;
                }
                int count = fmeaCounts.getOrDefault(c.getId(), 0);
                children.add(new ComponentNode(c, c.getCmpCategory(), count, List.of()));
            }
            nodes.add(new SystemNode(sys.getId(), sys.getSysName(), sys.getTplKey(),
                    sys.getSortNo(), children));
        }
        return nodes;
    }

    /** 某元件的 FMEA 明细（"查看 FMEA / RCM"弹窗） */
    public List<FmRecord> componentFmea(Long componentId) {
        return fmRecordMapper.selectList(new LambdaQueryWrapper<FmRecord>()
                .eq(FmRecord::getComponentId, componentId)
                .orderByAsc(FmRecord::getFmNo));
    }

    private Map<Long, Integer> fmeaCountByComponent(Long equipmentId) {
        Map<Long, Integer> counts = new HashMap<>();
        List<FmRecord> all = fmRecordMapper.selectList(new LambdaQueryWrapper<FmRecord>()
                .eq(FmRecord::getEquipmentId, equipmentId));
        for (FmRecord fm : all) {
            if (fm.getComponentId() != null) {
                counts.merge(fm.getComponentId(), 1, Integer::sum);
            }
        }
        return counts;
    }

    // ---------------------------------------------------------------- 添加系统

    /** 添加系统结果：新系统 + 自动关联的元件 + 带出的 FMEA 条数 */
    public record CreateSystemResult(MdSystem system, List<Component> comps, int fmeaCount) {}

    /**
     * 添加系统：tplKey 非空走内置模板（自动关联推荐元件并带出默认 FMEA），
     * 否则按自定义名称创建空系统。
     */
    @Audit(bizType = "SYS", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public CreateSystemResult createSystem(Long equipmentId, String tplKey, String sysName) {
        Equipment eq = equipmentService.get(equipmentId);
        BomTemplateService.SysTpl tpl = null;
        String name;
        if (tplKey != null && !tplKey.isBlank()) {
            tpl = bomTemplateService.systemTemplate(tplKey.trim());
            name = tpl.name();
        } else {
            name = requireText(sysName, "系统名称", 100);
        }
        assertSystemNameUnique(equipmentId, name, null);

        MdSystem sys = new MdSystem();
        sys.setEquipmentId(eq.getId());
        sys.setSysName(name);
        sys.setTplKey(tpl == null ? null : tpl.key());
        sys.setSortNo(systemMapper.selectCount(new LambdaQueryWrapper<MdSystem>()
                .eq(MdSystem::getEquipmentId, equipmentId)).intValue());
        sys.setRev(0);
        sys.setDeleted(0);
        systemMapper.insert(sys);
        AuditContext.bizNo(sys.getSysName());

        List<Component> comps = new ArrayList<>();
        int fmeaCount = 0;
        if (tpl != null) {
            for (String category : tpl.suggestions()) {
                TplPackage pkg = bomTemplateService.componentPackageByCategory(category);
                comps.add(addComponentFromLib(sys, pkg));
            }
            for (Component c : comps) {
                fmeaCount += componentFmea(c.getId()).size();
            }
        }
        return new CreateSystemResult(sys, comps, fmeaCount);
    }

    // ---------------------------------------------------------------- 添加元件

    /**
     * 向系统添加元件：category（元件库类别名）非空走元件库并生成默认 FMEA；
     * 否则按自定义元件创建（cmpName + positionNo 必填，不带默认数据）。
     */
    @Audit(bizType = "CMP", action = "CREATE_FROM_LIB")
    @Transactional(rollbackFor = Exception.class)
    public Component addComponent(Long systemId, String category, String cmpName, String positionNo) {
        MdSystem sys = systemMapper.selectById(systemId);
        if (sys == null) {
            throw new BizException("SYS_NOT_FOUND", "系统不存在：" + systemId);
        }
        if (category != null && !category.isBlank()) {
            TplPackage pkg = bomTemplateService.componentPackageByCategory(category);
            return addComponentFromLib(sys, pkg);
        }
        return addCustomComponent(sys, cmpName, positionNo);
    }

    /** 元件库套用：建部件 + 按模板失效模式逐条生成草稿 FMEA */
    private Component addComponentFromLib(MdSystem sys, TplPackage pkg) {
        Equipment eq = equipmentService.get(sys.getEquipmentId());
        String position = pkg.getEqCategory();
        assertPositionUnique(eq.getId(), position, null);
        assertCategoryUnique(sys.getId(), pkg.getEqCategory());

        List<TplFmea> items = bomTemplateService.packageItems(pkg.getId());
        if (items.isEmpty()) {
            throw new BizException("CMP_LIB_EMPTY", "元件库模板包没有失效模式数据：" + pkg.getTplNo());
        }
        TplFmea first = items.get(0);

        Component c = new Component();
        c.setEquipmentId(eq.getId());
        c.setSystemId(sys.getId());
        c.setWorkshopId(eq.getWorkshopId());
        c.setCmpCategory(pkg.getEqCategory());
        c.setFunctionDesc(first.getFunctionDesc());
        c.setPerfStd(first.getPerfStd());
        c.setPositionNo(position);
        c.setQuantity(1);
        c.setCriticality("MID");
        c.setSourceDoc(pkg.getSourceDoc());
        c.setStatus("DRAFT");
        c.setRev(0);
        c.setDeleted(0);
        String lineCode = workshopService.lineCodeOfStation(eq.getWorkshopId());
        c.setCmpNo(noGenerator.next(SeqKey.CMP, lineCode));
        componentMapper.insert(c);
        AuditContext.bizNo(c.getCmpNo());

        for (TplFmea item : items) {
            FmRecord saved = generateFm(eq.getId(), c.getId(), item);
            // M3-06：内置 RCM 决策带出（JSON 非空时生成 DRAFT 决策；已有则幂等跳过）
            if (item.getRcmDecisionJson() != null && !item.getRcmDecisionJson().isBlank()) {
                rcmDecisionService.createFromTemplate(saved, item.getRcmDecisionJson());
            }
        }
        return c;
    }

    /** 自定义元件：不带默认数据，由用户在 FMEA 页补充分析 */
    private Component addCustomComponent(MdSystem sys, String cmpName, String positionNo) {
        Equipment eq = equipmentService.get(sys.getEquipmentId());
        String name = requireText(cmpName, "元件名称", 100);
        String position = requireText(positionNo, "位号/安装位置", 100).trim();
        assertPositionUnique(eq.getId(), position, null);

        Component c = new Component();
        c.setEquipmentId(eq.getId());
        c.setSystemId(sys.getId());
        c.setWorkshopId(eq.getWorkshopId());
        c.setCmpCategory(name);
        c.setFunctionDesc(name + "功能（待补充：请在 FMEA 页完善功能与性能标准）");
        c.setPerfStd("待补充");
        c.setPositionNo(position);
        c.setQuantity(1);
        c.setCriticality("MID");
        c.setSourceDoc("自定义元件");
        c.setStatus("DRAFT");
        c.setRev(0);
        c.setDeleted(0);
        String lineCode = workshopService.lineCodeOfStation(eq.getWorkshopId());
        c.setCmpNo(noGenerator.next(SeqKey.CMP, lineCode));
        componentMapper.insert(c);
        AuditContext.bizNo(c.getCmpNo());
        return c;
    }

    /** 元件库失效模式 → 草稿 FMEA（与手工录入共用编号 / 校验 / 风险计算） */
    private FmRecord generateFm(Long equipmentId, Long componentId, TplFmea item) {
        FmRecord fm = new FmRecord();
        fm.setEquipmentId(equipmentId);
        fm.setComponentId(componentId);
        fm.setFunctionDesc(item.getFunctionDesc());
        fm.setPerfStd(item.getPerfStd());
        fm.setFunctionFailure(item.getFunctionFailure());
        fm.setFailureMode(item.getFailureMode());
        fm.setFailureCause(item.getFailureCause());
        fm.setLocalEffect(item.getLocalEffect());
        fm.setFinalEffect(item.getFinalEffect());
        fm.setSevereConsequence(item.getSevereConsequence());
        fm.setPrevention(item.getPrevention());
        fm.setDetection(item.getDetection());
        fm.setS(item.getSuggestS());
        fm.setO(item.getSuggestO());
        fm.setD(item.getSuggestD());
        fm.setOEvidence(item.getOEvidence());
        fm.setScoreBasis(item.getScoreHint());
        return fmRecordService.create(fm);
    }

    // ---------------------------------------------------------------- 删除（级联）

    /** 删除系统：级联逻辑删除其下元件及全部 FMEA */
    @Audit(bizType = "SYS", action = "DELETE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public DeleteResult deleteSystem(Long id) {
        MdSystem sys = systemMapper.selectById(id);
        if (sys == null) {
            throw new BizException("SYS_NOT_FOUND", "系统不存在：" + id);
        }
        AuditContext.snapshotBefore(sys);
        AuditContext.bizNo(sys.getSysName());
        List<Component> comps = componentMapper.selectList(new LambdaQueryWrapper<Component>()
                .eq(Component::getSystemId, id));
        int fmea = 0;
        for (Component c : comps) {
            fmea += removeFmeaOfComponent(c.getId());
            componentMapper.deleteById(c.getId());
        }
        systemMapper.deleteById(id);
        return new DeleteResult(comps.size(), fmea);
    }

    /** 删除元件：级联逻辑删除其 FMEA */
    @Audit(bizType = "CMP", action = "DELETE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public DeleteResult deleteComponent(Long id) {
        Component c = componentMapper.selectById(id);
        if (c == null) {
            throw new BizException("COMPONENT_NOT_FOUND", "部件不存在：" + id);
        }
        AuditContext.snapshotBefore(c);
        AuditContext.bizNo(c.getCmpNo());
        int fmea = removeFmeaOfComponent(id);
        componentMapper.deleteById(id);
        return new DeleteResult(1, fmea);
    }

    private int removeFmeaOfComponent(Long componentId) {
        List<FmRecord> list = fmRecordMapper.selectList(new LambdaQueryWrapper<FmRecord>()
                .eq(FmRecord::getComponentId, componentId));
        for (FmRecord fm : list) {
            fmRecordMapper.deleteById(fm.getId());
        }
        return list.size();
    }

    // ---------------------------------------------------------------- 约束

    private void assertSystemNameUnique(Long equipmentId, String sysName, Long excludeId) {
        LambdaQueryWrapper<MdSystem> qw = new LambdaQueryWrapper<MdSystem>()
                .eq(MdSystem::getEquipmentId, equipmentId)
                .eq(MdSystem::getSysName, sysName);
        if (excludeId != null) {
            qw.ne(MdSystem::getId, excludeId);
        }
        if (systemMapper.selectCount(qw) > 0) {
            throw new BizException("SYS_NAME_DUPLICATE", "该设备下系统名称已存在：" + sysName);
        }
    }

    private void assertCategoryUnique(Long systemId, String category) {
        Long count = componentMapper.selectCount(new LambdaQueryWrapper<Component>()
                .eq(Component::getSystemId, systemId)
                .eq(Component::getCmpCategory, category));
        if (count != null && count > 0) {
            throw new BizException("CMP_CATEGORY_DUPLICATE", "该系统下已存在同名元件：" + category);
        }
    }

    private void assertPositionUnique(Long equipmentId, String positionNo, Long excludeId) {
        LambdaQueryWrapper<Component> qw = new LambdaQueryWrapper<Component>()
                .eq(Component::getEquipmentId, equipmentId)
                .eq(Component::getPositionNo, positionNo);
        if (excludeId != null) {
            qw.ne(Component::getId, excludeId);
        }
        if (componentMapper.selectCount(qw) > 0) {
            throw new BizException("CMP_POSITION_DUPLICATE",
                    "该设备下位号已存在：" + positionNo + "，同一设备内位号不能重复");
        }
    }

    private String requireText(String value, String label, int maxLen) {
        String v = value == null ? "" : value;
        if (v.isBlank()) {
            throw new BizException("BOM_FIELD_REQUIRED", label + "不能为空");
        }
        if (maxLen > 0 && v.trim().length() > maxLen) {
            throw new BizException("BOM_FIELD_TOO_LONG", label + "不能超过 " + maxLen + " 字");
        }
        return v;
    }
}
