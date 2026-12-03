package com.fmeca.biz.exchange.export;

import cn.idev.excel.FastExcel;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.service.FmRecordService;
import com.fmeca.biz.analysis.md.entity.Component;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.entity.Post;
import com.fmeca.biz.analysis.md.entity.Workshop;
import com.fmeca.biz.analysis.md.mapper.ComponentMapper;
import com.fmeca.biz.analysis.md.mapper.EquipmentMapper;
import com.fmeca.biz.analysis.md.mapper.PostMapper;
import com.fmeca.biz.analysis.md.mapper.WorkshopMapper;
import com.fmeca.biz.analysis.md.service.ComponentService;
import com.fmeca.biz.analysis.md.service.EquipmentService;
import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.biz.analysis.rcm.service.RcmDecisionService;
import com.fmeca.biz.analysis.rcm.service.RcmStrategyService;
import com.fmeca.biz.exchange.service.ComponentSheetImporter;
import com.fmeca.biz.exchange.service.EquipmentSheetImporter;
import com.fmeca.biz.exchange.service.FmeaSheetImporter;
import com.fmeca.biz.exchange.service.RcmSheetImporter;
import com.fmeca.biz.exchange.service.StrategySheetImporter;
import com.fmeca.biz.exchange.support.SheetCode;
import com.fmeca.framework.sys.domain.SysUser;
import com.fmeca.framework.sys.mapper.SysUserMapper;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 列表数据导出（M5-03，FR-11.3）：任意列表按当前筛选导出 Excel，
 * 列与导入模板一致（可回导）；引用列回显业务编号/名称而非内部 id。
 */
@Service
public class ListExportService {

    private final EquipmentService equipmentService;
    private final ComponentService componentService;
    private final FmRecordService fmRecordService;
    private final RcmDecisionService rcmDecisionService;
    private final RcmStrategyService rcmStrategyService;
    private final EquipmentMapper equipmentMapper;
    private final ComponentMapper componentMapper;
    private final WorkshopMapper workshopMapper;
    private final PostMapper postMapper;
    private final SysUserMapper userMapper;

    public ListExportService(EquipmentService equipmentService, ComponentService componentService,
                             FmRecordService fmRecordService, RcmDecisionService rcmDecisionService,
                             RcmStrategyService rcmStrategyService, EquipmentMapper equipmentMapper,
                             ComponentMapper componentMapper, WorkshopMapper workshopMapper,
                             PostMapper postMapper, SysUserMapper userMapper) {
        this.equipmentService = equipmentService;
        this.componentService = componentService;
        this.fmRecordService = fmRecordService;
        this.rcmDecisionService = rcmDecisionService;
        this.rcmStrategyService = rcmStrategyService;
        this.equipmentMapper = equipmentMapper;
        this.componentMapper = componentMapper;
        this.workshopMapper = workshopMapper;
        this.postMapper = postMapper;
        this.userMapper = userMapper;
    }

    public byte[] export(SheetCode code, ExportParams p) {
        List<List<String>> head = TemplateExportService.headersOf(code).stream()
                .map(List::of).toList();
        List<List<Object>> rows = switch (code) {
            case EQUIPMENT -> equipmentRows(p);
            case COMPONENT -> componentRows(p);
            case FMEA -> fmRows(p);
            case RCM -> rcmRows(p);
            case STRATEGY -> strategyRows(p);
        };
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        FastExcel.write(out).sheet(0, "导出").head(head).doWrite(rows);
        return out.toByteArray();
    }

    /** 导出筛选参数（与各列表接口一致） */
    public record ExportParams(Long equipmentId, Long componentId, Long workshopId, String lineCode,
                               String criticality, String status, String keyword,
                               String riskLevel, String needRcm, Long rcmId) {
    }

    private Map<Long, String> workshopNames() {
        Map<Long, String> m = new HashMap<>();
        for (Workshop w : workshopMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>())) {
            m.put(w.getId(), w.getNodeName());
        }
        return m;
    }

    private Map<Long, String> postNames() {
        Map<Long, String> m = new HashMap<>();
        for (Post po : postMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>())) {
            m.put(po.getId(), po.getPostName());
        }
        return m;
    }

    private Map<Long, String> userNames() {
        Map<Long, String> m = new HashMap<>();
        for (SysUser u : userMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>())) {
            m.put(u.getUserId(), u.getNickName());
        }
        return m;
    }

    private Map<Long, String> eqNos() {
        Map<Long, String> m = new HashMap<>();
        for (Equipment e : equipmentMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>())) {
            m.put(e.getId(), e.getEqNo());
        }
        return m;
    }

    private Map<Long, String> cmpNos() {
        Map<Long, String> m = new HashMap<>();
        for (Component c : componentMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>())) {
            m.put(c.getId(), c.getCmpNo());
        }
        return m;
    }

    private List<List<Object>> equipmentRows(ExportParams p) {
        Map<Long, String> wsNames = workshopNames();
        Map<Long, String> users = userNames();
        Page<Equipment> page = equipmentService.page(1, 10000, p.lineCode(), p.workshopId(),
                p.criticality(), p.status(), p.keyword());
        List<List<Object>> rows = new ArrayList<>();
        for (Equipment e : page.getRecords()) {
            rows.add(List.of(
                    nz(e.getEqNo()), nz(e.getEqName()), nz(e.getManufacturer()), nz(e.getModelSpec()),
                    nz(e.getSerialNo()), nz(e.getLocation()), wsNames.getOrDefault(e.getWorkshopId(), ""),
                    nz(e.getFunctionDesc()), nz(e.getPerfStd()), critLabel(e.getCriticality()),
                    n2(e.getRunHours()), runSourceLabel(e.getRunSource()),
                    nz(e.getLoadCondition()), nz(e.getEnvCondition()), nz(e.getConsequenceDesc()),
                    nz(e.getSourceDoc()), n2(e.getWalkthroughDate()), nz(e.getTeam()),
                    e.getPreparedBy() == null ? "" : users.getOrDefault(e.getPreparedBy(), ""),
                    nz(e.getDocVersion()), n2(e.getPreparedDate()), n2(e.getReviewDate()), n2(e.getCommissionDate()),
                    nz(e.getEamEqNo()), nz(e.getRemark())));
        }
        return rows;
    }

    private List<List<Object>> componentRows(ExportParams p) {
        Map<Long, String> eqNos = eqNos();
        Map<Long, String> sysNames = new HashMap<>();
        Map<Long, String> users = userNames();
        List<Component> list = componentService.list(p.equipmentId(), p.keyword());
        List<List<Object>> rows = new ArrayList<>();
        for (Component c : list) {
            rows.add(List.of(
                    nz(c.getCmpNo()), eqNos.getOrDefault(c.getEquipmentId(), ""), "",
                    nz(c.getCmpCategory()), nz(c.getFunctionDesc()), nz(c.getPerfStd()), nz(c.getPositionNo()),
                    nz(c.getManufacturer()), nz(c.getModelSpec()), n2(c.getQuantity()), critLabel(c.getCriticality()),
                    n2(c.getRunHours()), nz(c.getSpecialCond()), nz(c.getSourceDoc()),
                    c.getConfirmedBy() == null ? "" : users.getOrDefault(c.getConfirmedBy(), ""),
                    n2(c.getConfirmedDate()), nz(c.getRemark())));
        }
        return rows;
    }

    private List<List<Object>> fmRows(ExportParams p) {
        Map<Long, String> eqNos = eqNos();
        Map<Long, String> cmpNos = cmpNos();
        List<FmRecord> list = fmRecordService.list(p.equipmentId(), p.componentId(),
                p.riskLevel(), p.needRcm(), p.status(), p.keyword());
        List<List<Object>> rows = new ArrayList<>();
        for (FmRecord f : list) {
            rows.add(List.of(
                    nz(f.getFmNo()), eqNos.getOrDefault(f.getEquipmentId(), ""),
                    cmpNos.getOrDefault(f.getComponentId(), ""),
                    nz(f.getFunctionDesc()), nz(f.getPerfStd()), nz(f.getFunctionFailure()),
                    nz(f.getFailureMode()), nz(f.getFailureCause()), nz(f.getLocalEffect()), nz(f.getFinalEffect()),
                    ynLabel(f.getSevereConsequence()), nz(f.getPrevention()), nz(f.getDetection()),
                    n2(f.getS()), n2(f.getO()), n2(f.getD()),
                    n2(f.getRpn()), riskLabel(f.getRiskLevel()), ynAuto(f.getNeedRcm()), priorityLabel(f.getActionPriority()),
                    nz(f.getScoreBasis()), oEvidenceLabel(f.getOEvidence()), nz(f.getMeasure()),
                    measureTargetLabel(f.getMeasureTarget()), n2(f.getTargetScore()),
                    n2(f.getDeptId()),
                    n2(f.getPlanDate()), n2(f.getRetestS()), n2(f.getRetestO()), n2(f.getRetestD()), n2(f.getMeasureVerifiedDate()),
                    nz(f.getConclusion()), nz(f.getRcmNo())));
        }
        return rows;
    }

    private List<List<Object>> rcmRows(ExportParams p) {
        Map<Long, String> users = userNames();
        List<RcmDecision> list = rcmDecisionService.list(p.equipmentId(), p.status());
        List<List<Object>> rows = new ArrayList<>();
        for (RcmDecision r : list) {
            rows.add(List.of(
                    nz(r.getRcmNo()), nz(r.getFmNo()),
                    consequenceLabel(r.getConsequenceType()), ynLabel(r.getSafetyEnvConsequence()),
                    ynLabel(r.getHiddenFunction()), ynLabel(r.getDetectableSign()),
                    nz(r.getPfInterval()), nz(r.getPfBasis()),
                    vfyLabel(r.getStateTaskApplicable()), nz(r.getStateTaskDesc()),
                    vfyLabel(r.getRestoreTaskApplicable()), nz(r.getRestoreTaskDesc()),
                    vfyLabel(r.getReplaceTaskApplicable()), nz(r.getReplaceTaskDesc()),
                    nz(r.getHiddenTestReq()), nz(r.getNoTaskDisposal()),
                    strategyLabel(r.getFinalStrategy()), nz(r.getStrategyBasis()),
                    nz(r.getInitCycle()), nz(r.getCycleBasis()), nz(r.getVerifyMetric()),
                    nz(r.getReviewResult()),
                    r.getReviewerId() == null ? "" : users.getOrDefault(r.getReviewerId(), ""),
                    n2(r.getReviewDate()), statusLabel(r.getStatus())));
        }
        return rows;
    }

    private List<List<Object>> strategyRows(ExportParams p) {
        Map<Long, String> postNames = postNames();
        Map<Long, String> users = userNames();
        List<RcmStrategy> list = rcmStrategyService.list(p.rcmId(), p.status());
        List<List<Object>> rows = new ArrayList<>();
        for (RcmStrategy s : list) {
            rows.add(List.of(
                    nz(s.getStNo()), nz(s.getRcmNo()),
                    taskTypeLabel(s.getTaskType()), nz(s.getTaskName()), nz(s.getTargetPoint()),
                    vfyLabel(s.getApplicable()), nz(s.getEffectiveBasis()),
                    cycleUnitLabel(s.getCycleUnit()), n2(s.getCycleValue()), nz(s.getCycleBasis()),
                    nz(s.getPfInterval()), vfyLabel(s.getWarnWindowEnough()),
                    nz(s.getMeterSource()), n2(s.getMeterValue()),
                    n2(s.getPilotCycle()), nz(s.getVerifyMetric()), nz(s.getVerifyTarget()), nz(s.getVerifyResult()),
                    n2(s.getAdjustedCycle()),
                    s.getPostId() == null ? "" : postNames.getOrDefault(s.getPostId(), ""),
                    s.getApproverId() == null ? "" : users.getOrDefault(s.getApproverId(), ""),
                    n2(s.getApproveDate()), statusLabel(s.getStatus()), nz(s.getRemark())));
        }
        return rows;
    }

    // ---------- 码→中文 ----------

    private static Object n2(Integer v) {
        return v == null ? "" : v;
    }

    private static Object n2(Long v) {
        return v == null ? "" : v.toString();
    }

    private static Object n2(BigDecimal v) {
        return v == null ? "" : v;
    }

    private static Object n2(LocalDate v) {
        return v == null ? "" : v.toString();
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static Object nz(LocalDate d) {
        return d == null ? "" : d.toString();
    }

    private static String critLabel(String v) {
        return switch (nz(v)) {
            case "HIGH" -> "高";
            case "MID" -> "中";
            case "LOW" -> "低";
            default -> nz(v);
        };
    }

    private static String runSourceLabel(String v) {
        return switch (nz(v)) {
            case "METER" -> "计量";
            case "MANUAL" -> "人工";
            case "EVENT" -> "事件";
            default -> nz(v);
        };
    }

    private static String ynLabel(String v) {
        return switch (nz(v)) {
            case "Y" -> "是";
            case "N" -> "否";
            case "TBC" -> "待确认";
            default -> nz(v);
        };
    }

    private static String ynAuto(String v) {
        return switch (nz(v)) {
            case "Y" -> "是";
            case "N" -> "否";
            default -> nz(v);
        };
    }

    private static String vfyLabel(String v) {
        return switch (nz(v)) {
            case "Y" -> "是";
            case "N" -> "否";
            case "VFY" -> "待验证";
            case "TBC" -> "待确认";
            default -> nz(v);
        };
    }

    private static String riskLabel(String v) {
        return switch (nz(v)) {
            case "EXTREME" -> "极高";
            case "HIGH" -> "高";
            case "MEDIUM" -> "中";
            case "LOW" -> "低";
            default -> nz(v);
        };
    }

    private static String priorityLabel(String v) {
        return switch (nz(v)) {
            case "URGENT" -> "紧急";
            case "PLAN" -> "计划";
            case "EVAL" -> "评估";
            case "ROUTINE" -> "常规";
            default -> nz(v);
        };
    }

    private static String oEvidenceLabel(String v) {
        return switch (nz(v)) {
            case "LEDGER" -> "本设备台账";
            case "PEER" -> "同类设备统计";
            case "VENDOR" -> "厂家寿命数据";
            case "EXPERT" -> "专家估计";
            default -> nz(v);
        };
    }

    private static String measureTargetLabel(String v) {
        return switch (nz(v)) {
            case "S" -> "S";
            case "O" -> "O";
            case "D" -> "D";
            case "COMBO" -> "多项";
            default -> nz(v);
        };
    }

    private static String consequenceLabel(String v) {
        return switch (nz(v)) {
            case "HIDDEN" -> "隐蔽";
            case "SAFETY" -> "安全";
            case "ENV" -> "环境";
            case "OPS" -> "运行";
            case "QUALITY" -> "质量";
            case "NON_OPS" -> "非运行";
            case "COMBO" -> "组合";
            default -> nz(v);
        };
    }

    private static String strategyLabel(String v) {
        return switch (nz(v)) {
            case "STATE_MON" -> "状态监测";
            case "PERIODIC_INSPECT" -> "定期检查";
            case "PERIODIC_RESTORE" -> "定期恢复";
            case "PERIODIC_REPLACE" -> "定期更换";
            case "HIDDEN_TEST" -> "隐蔽功能测试";
            case "RUN_TO_FAIL" -> "故障后维修";
            case "DESIGN_CHANGE" -> "设计改进";
            case "COMBO" -> "组合策略";
            case "TO_REVIEW" -> "待评审";
            default -> nz(v);
        };
    }

    private static String taskTypeLabel(String v) {
        return switch (nz(v)) {
            case "STATE_MON" -> "状态监测";
            case "PERIODIC_INSPECT" -> "定期检查";
            case "PERIODIC_RESTORE" -> "定期恢复";
            case "PERIODIC_REPLACE" -> "定期更换";
            case "FUNCTION_TEST" -> "功能测试";
            case "LUBE" -> "润滑";
            case "MODIFY" -> "改进";
            case "RUN_TO_FAIL" -> "故障后维修";
            default -> nz(v);
        };
    }

    private static String cycleUnitLabel(String v) {
        return switch (nz(v)) {
            case "SHIFT" -> "班";
            case "DAY" -> "天";
            case "WEEK" -> "周";
            case "MONTH" -> "月";
            case "QUARTER" -> "季";
            case "YEAR" -> "年";
            case "RUN_HOUR" -> "运行小时";
            case "CYCLE_COUNT" -> "循环次数";
            case "EVENT" -> "事件触发";
            case "STATE" -> "状态触发";
            default -> nz(v);
        };
    }

    private static String statusLabel(String v) {
        return switch (nz(v)) {
            case "DRAFT" -> "草稿";
            case "PENDING" -> "待评审";
            case "APPROVED" -> "已批准";
            case "RETURNED" -> "退回修改";
            case "DISABLED" -> "已停用";
            default -> nz(v);
        };
    }
}
