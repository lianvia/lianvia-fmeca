package com.fmeca.biz.support.tpl.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.service.FmRecordService;
import com.fmeca.biz.analysis.md.mapper.ComponentMapper;
import com.fmeca.biz.analysis.md.mapper.EquipmentMapper;
import com.fmeca.biz.standard.entity.StdDoc;
import com.fmeca.biz.standard.entity.StdInspection;
import com.fmeca.biz.standard.entity.StdLube;
import com.fmeca.biz.standard.entity.StdPatrol;
import com.fmeca.biz.standard.entity.StdPm;
import com.fmeca.biz.standard.mapper.StdDocMapper;
import com.fmeca.biz.standard.mapper.StdInspectionMapper;
import com.fmeca.biz.standard.mapper.StdLubeMapper;
import com.fmeca.biz.standard.mapper.StdPatrolMapper;
import com.fmeca.biz.standard.mapper.StdPmMapper;
import com.fmeca.biz.support.tpl.entity.TplApplyLog;
import com.fmeca.biz.support.tpl.entity.TplFmea;
import com.fmeca.biz.support.tpl.entity.TplPackage;
import com.fmeca.biz.support.tpl.entity.TplStd;
import com.fmeca.biz.support.tpl.mapper.TplApplyLogMapper;
import com.fmeca.biz.support.tpl.mapper.TplFmeaMapper;
import com.fmeca.biz.support.tpl.mapper.TplPackageMapper;
import com.fmeca.biz.support.tpl.mapper.TplStdMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.common.util.PlaceholderUtils;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.sys.facade.UserFacade;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.factory.FactoryContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 模板套用向导（M6-03，FR-15.4~15.6）。
 *
 * - preview：将生成的条目统计 + 未替换占位符清单（不落库）；
 * - apply：一个事务生成全 DRAFT 草稿——FMEA（模板建议 S/O/D）+ 四类标准（占位符替换）；
 *   FMEA 的评分依据固定写入"模板建议值待复核"标记（FR-15.5 建议值纪律：提交前必须人工替换）；
 * - 留痕：tpl_apply_log 保存编号清单与未替换占位符计数（FR-15.6）。
 * 一期不生成 SOP（与 tpl_apply_log.generated_json 的 FM/ST/SP/PT/LUB/PM 口径一致）。
 */
@Service
@RequiredArgsConstructor
public class TplApplyService {

    /** FR-15.5：建议分值的评分依据固定为待复核标记（≥20 字，显式要求人工替换） */
    private static final String SCORE_BIAS_PLACEHOLDER = "【模板建议值待复核】套用自模板包，提交前必须替换为实测取证依据（文件编号含版本与日期）";

    /** 模板无法给出 O 取证来源：统一按同类设备统计（PEER）落库并列入待复核 */
    private static final String DEFAULT_O_EVIDENCE = "PEER";

    private final TplPackageMapper packageMapper;
    private final TplFmeaMapper fmeaMapper;
    private final TplStdMapper stdMapper;
    private final TplApplyLogMapper applyLogMapper;
    private final StdDocMapper docMapper;
    private final StdInspectionMapper inspectionMapper;
    private final StdPatrolMapper patrolMapper;
    private final StdLubeMapper lubeMapper;
    private final StdPmMapper pmMapper;
    private final EquipmentMapper equipmentMapper;
    private final ComponentMapper componentMapper;
    private final FmRecordService fmRecordService;
    private final NoGenerator noGenerator;
    private final ObjectMapper objectMapper;
    private final UserFacade userFacade;

    // ---------- 预览（不落库） ----------

    public Map<String, Object> preview(Long packageId, Long equipmentId, Long componentId, Map<String, String> vars) {
        TplPackage pkg = requirePkg(packageId);
        requireEquipment(equipmentId);
        if (componentId != null) {
            requireComponent(componentId, equipmentId);
        }
        Map<String, String> context = varContext(equipmentId, componentId, vars);

        List<TplFmea> fmeas = fmeaMapper.selectList(new LambdaQueryWrapper<TplFmea>()
                .eq(TplFmea::getPackageId, packageId).orderByAsc(TplFmea::getSeqNo));
        List<TplStd> stds = stdMapper.selectList(new LambdaQueryWrapper<TplStd>()
                .eq(TplStd::getPackageId, packageId).orderByAsc(TplStd::getStdType, TplStd::getSeqNo));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("tplNo", pkg.getTplNo());
        out.put("tplVersion", pkg.getVersion());
        out.put("fmeaCount", fmeas.size());
        Map<String, Long> byType = new LinkedHashMap<>();
        for (TplStd s : stds) {
            byType.merge(s.getStdType(), 1L, Long::sum);
        }
        out.put("stdByType", byType);
        Map<String, Object> scan = scanUnresolved(stds, context);
        out.put("needReplaceCnt", scan.get("count"));
        out.put("unresolved", scan.get("list"));
        out.put("needScoreBasisCnt", fmeas.stream().filter(f -> f.getSuggestS() != null).count());
        return out;
    }

    /** 扫描标准项三文本字段中无法替换的 {{占位符}}（preview 与 apply 共用口径） */
    private Map<String, Object> scanUnresolved(List<TplStd> stds, Map<String, String> context) {
        List<Map<String, Object>> unresolved = new ArrayList<>();
        int count = 0;
        for (TplStd s : stds) {
            for (String field : List.of("judgeText", "disposal", "recordReq")) {
                String text = switch (field) {
                    case "judgeText" -> s.getJudgeText();
                    case "disposal" -> s.getDisposal();
                    default -> s.getRecordReq();
                };
                List<String> hit = PlaceholderUtils.unresolved(text, context);
                if (!hit.isEmpty()) {
                    unresolved.add(Map.of("stdType", s.getStdType(), "seqNo", s.getSeqNo(),
                            "itemName", s.getItemName() == null ? "" : s.getItemName(), "field", field, "vars", hit));
                    count += hit.size();
                }
            }
        }
        return Map.of("count", count, "list", unresolved);
    }

    // ---------- 套用（一个事务，全 DRAFT） ----------

    @Audit(bizType = "TPL_APPLY", action = "APPLY")
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> apply(Long packageId, Long equipmentId, Long componentId, Map<String, String> vars) {
        TplPackage pkg = requirePkg(packageId);
        requireEquipment(equipmentId);
        requireComponent(componentId, equipmentId);
        Map<String, String> context = varContext(equipmentId, componentId, vars);

        List<String> fmNos = new ArrayList<>();
        List<Map<String, Object>> docs = new ArrayList<>();
        int needReplaceCnt = 0;
        int scoreBasisCnt = 0;

        // 1) FMEA 草稿：模板建议 S/O/D 照抄，评分依据固定"待复核"标记（FR-15.5）
        for (TplFmea tpl : fmeaMapper.selectList(new LambdaQueryWrapper<TplFmea>()
                .eq(TplFmea::getPackageId, packageId).orderByAsc(TplFmea::getSeqNo))) {
            FmRecord fm = new FmRecord();
            fm.setEquipmentId(equipmentId);
            fm.setComponentId(componentId);
            fm.setFunctionDesc(tpl.getFunctionDesc());
            fm.setPerfStd(tpl.getPerfStd());
            fm.setFunctionFailure(tpl.getFunctionFailure());
            fm.setFailureMode(tpl.getFailureMode());
            fm.setFailureCause(tpl.getFailureCause());
            fm.setLocalEffect(tpl.getLocalEffect());
            fm.setFinalEffect(tpl.getFinalEffect());
            fm.setSevereConsequence(tpl.getSevereConsequence());
            // 模板未提供预防/探测措施时兜底为待补充标记（FM 必填校验强制），套用后须人工补充（FR-15.6 纪律）
            fm.setPrevention(tpl.getPrevention() == null || tpl.getPrevention().isBlank()
                    ? "▲待补充：模板未提供预防措施，套用后须按设备实际维护手段填写" : tpl.getPrevention());
            fm.setDetection(tpl.getDetection() == null || tpl.getDetection().isBlank()
                    ? "▲待补充：模板未提供探测措施，套用后须按设备实际检出手段填写" : tpl.getDetection());
            fm.setOEvidence(DEFAULT_O_EVIDENCE);
            fm.setScoreBasis(SCORE_BIAS_PLACEHOLDER);
            if (tpl.getSuggestS() != null) {
                fm.setS(tpl.getSuggestS());
                fm.setO(tpl.getSuggestO());
                fm.setD(tpl.getSuggestD());
                scoreBasisCnt++; // 照抄了建议分值 → 评分依据为待复核标记
            }
            FmRecord saved = fmRecordService.createImported(fm, null);
            fmNos.add(saved.getFmNo());
        }

        // 2) 四类标准草稿：同类型多条模板项归入同一个 doc（seq 1..n）
        List<TplStd> allStd = stdMapper.selectList(new LambdaQueryWrapper<TplStd>()
                .eq(TplStd::getPackageId, packageId).orderByAsc(TplStd::getStdType, TplStd::getSeqNo));
        // 占位符扫描（与 preview 同口径）：无法替换的 {{变量}} 计入 need_replace_cnt 并随返回返回清单
        Map<String, Object> scan = scanUnresolved(allStd, context);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> unresolvedList = (List<Map<String, Object>>) scan.get("list");
        needReplaceCnt = (Integer) scan.get("count");
        Map<String, List<TplStd>> grouped = new LinkedHashMap<>();
        for (TplStd s : allStd) {
            grouped.computeIfAbsent(s.getStdType(), k -> new ArrayList<>()).add(s);
        }
        Map<String, SeqKey> seqKeys = Map.of(
                "INSPECT", SeqKey.SP, "PATROL", SeqKey.PT, "LUBE", SeqKey.LUB, "PM", SeqKey.PM);
        Map<String, String> docTypes = Map.of(
                "INSPECT", "INSPECT", "PATROL", "PATROL", "LUBE", "LUBE", "PM", "PM");
        for (Map.Entry<String, List<TplStd>> group : grouped.entrySet()) {
            String type = group.getKey();
            SeqKey key = seqKeys.get(type);
            if (key == null) {
                continue; // 未知类型跳过（不阻断）
            }
            String docNo = noGenerator.next(key, null);
            StdDoc doc = new StdDoc();
            doc.setDocNo(docNo);
            doc.setDocType(docTypes.get(type));
            doc.setEquipmentId(equipmentId);
            doc.setComponentId(componentId);
            doc.setTitle(group.getValue().get(0).getItemName() + " 等共 " + group.getValue().size() + " 项");
            doc.setCurrentVersion("1.0");
            doc.setStatus("DRAFT");
            doc.setOwnerPostId(1L);
            doc.setRemark("套用自模板 " + pkg.getTplNo() + " v" + pkg.getVersion());
            doc.setRev(0);
            doc.setDeleted(0);
            docMapper.insert(doc);
            AuditContext.bizNo(docNo);

            int seq = 1;
            for (TplStd tpl : group.getValue()) {
                switch (type) {
                    case "INSPECT" -> insertInspection(docNo, equipmentId, componentId, pkg, tpl, context, seq++);
                    case "PATROL" -> insertPatrol(docNo, equipmentId, componentId, pkg, tpl, context, seq++);
                    case "LUBE" -> insertLube(docNo, equipmentId, componentId, pkg, tpl, context, seq++);
                    case "PM" -> insertPm(docNo, equipmentId, componentId, pkg, tpl, context, seq++);
                    default -> { /* 未知类型跳过 */ }
                }
            }
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("docNo", docNo);
            d.put("docType", type);
            d.put("items", group.getValue().size());
            docs.add(d);
        }

        // 3) 留痕（FR-15.6）
        String generatedJson;
        try {
            generatedJson = objectMapper.writeValueAsString(Map.of("fmNos", fmNos, "docs", docs));
        } catch (JsonProcessingException e) {
            throw new BizException("TPL_APPLY_JSON_FAILED", "套用结果序列化失败");
        }
        TplApplyLog log = new TplApplyLog();
        log.setFactoryId(FactoryContext.require()); // tpl_ 表不在租户拦截器范围，须显式写入
        log.setPackageId(packageId);
        log.setTplVersion(pkg.getVersion());
        log.setEquipmentId(equipmentId);
        log.setAppliedAt(LocalDateTime.now());
        log.setAppliedBy(userFacade.currentUserId());
        log.setGeneratedJson(generatedJson);
        log.setNeedReplaceCnt(needReplaceCnt);
        log.setStatus("GENERATED");
        log.setRev(0);
        log.setDeleted(0);
        applyLogMapper.insert(log);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("applyLogId", log.getId());
        out.put("fmNos", fmNos);
        out.put("docs", docs);
        out.put("needScoreBasisCnt", scoreBasisCnt);
        out.put("needReplaceCnt", needReplaceCnt);
        out.put("unresolved", unresolvedList);
        return out;
    }

    /** 确认/放弃套用记录（状态翻转） */
    @Transactional(rollbackFor = Exception.class)
    public TplApplyLog settle(Long logId, String action) {
        TplApplyLog log = applyLogMapper.selectById(logId);
        if (log == null) {
            throw new BizException("TPL_APPLY_NOT_FOUND", "套用记录不存在：" + logId);
        }
        if (!"GENERATED".equals(log.getStatus())) {
            throw new BizException("TPL_APPLY_SETTLED", "该记录已处理：" + log.getStatus());
        }
        log.setStatus("CONFIRMED".equalsIgnoreCase(action) ? "CONFIRMED" : "ABANDONED");
        applyLogMapper.updateById(log);
        return log;
    }

    public List<TplApplyLog> logs(Long equipmentId) {
        return applyLogMapper.selectList(new LambdaQueryWrapper<TplApplyLog>()
                .eq(equipmentId != null, TplApplyLog::getEquipmentId, equipmentId)
                .orderByDesc(TplApplyLog::getId));
    }

    // ---------- 内部 ----------

    private TplPackage requirePkg(Long packageId) {
        TplPackage pkg = packageMapper.selectById(packageId);
        if (pkg == null) {
            throw new BizException("TPL_NOT_FOUND", "模板包不存在：" + packageId);
        }
        if (!"PUBLISHED".equals(pkg.getStatus())) {
            throw new BizException("TPL_NOT_PUBLISHED", "仅已发布模板包可套用：" + pkg.getTplNo());
        }
        return pkg;
    }

    private void requireEquipment(Long equipmentId) {
        if (equipmentId == null || equipmentMapper.selectById(equipmentId) == null) {
            throw new BizException("TPL_EQ_NOT_FOUND", "设备不存在：" + equipmentId);
        }
    }

    private void requireComponent(Long componentId, Long equipmentId) {
        var cmp = componentMapper.selectById(componentId);
        if (cmp == null) {
            throw new BizException("TPL_CMP_NOT_FOUND", "部件不存在：" + componentId);
        }
        if (!equipmentId.equals(cmp.getEquipmentId())) {
            throw new BizException("TPL_CMP_MISMATCH", "部件不属于该设备：" + componentId);
        }
    }

    /** 占位符变量表：设备/部件上下文 + 用户补充 */
    private Map<String, String> varContext(Long equipmentId, Long componentId, Map<String, String> vars) {
        Map<String, String> context = new LinkedHashMap<>();
        if (equipmentId != null) {
            var eq = equipmentMapper.selectById(equipmentId);
            context.put("设备编号", eq.getEqNo());
            context.put("设备名称", eq.getEqName() == null ? "" : eq.getEqName());
        }
        if (componentId != null) {
            var cmp = componentMapper.selectById(componentId);
            context.put("部件编号", cmp.getCmpNo());
        }
        if (vars != null) {
            vars.forEach((k, v) -> {
                if (v != null && !v.isBlank()) {
                    context.put(k.trim(), v.trim());
                }
            });
        }
        return context;
    }

    private String replace(String text, Map<String, String> vars) {
        if (text == null) {
            return null;
        }
        for (Map.Entry<String, String> e : vars.entrySet()) {
            text = text.replace("{{" + e.getKey() + "}}", e.getValue());
            text = text.replace("{{ " + e.getKey() + " }}", e.getValue());
        }
        return text;
    }

    private String sourceOf(TplPackage pkg) {
        return "模板 " + pkg.getTplNo() + " v" + pkg.getVersion();
    }

    private void insertInspection(String docNo, Long equipmentId, Long componentId,
                                  TplPackage pkg, TplStd tpl, Map<String, String> vars, int seq) {
        StdInspection row = new StdInspection();
        row.setDocNo(docNo);
        row.setVersion("1.0");
        row.setSeqNo(seq);
        row.setEquipmentId(equipmentId);
        row.setComponentId(componentId);
        row.setFmNo(""); // NOT NULL 兜底：模板无上游引用，留待人工补链
        row.setRcmNo("");
        row.setStNo("");
        row.setItemName(tpl.getItemName());
        row.setMethod(tpl.getMethod() == null ? "按标准执行" : tpl.getMethod());
        row.setMeasurePos("");
        row.setTiming("");
        row.setCycleDesc(tpl.getCycleHint() == null ? "" : replace(tpl.getCycleHint(), vars));
        row.setPostId(1L);
        boolean numeric = tpl.getLowerLimit() != null && tpl.getUpperLimit() != null;
        row.setJudgeType(numeric ? "NUMERIC" : "QUALITATIVE");
        if (numeric) {
            row.setLowerLimit(tpl.getLowerLimit());
            row.setUpperLimit(tpl.getUpperLimit());
            row.setUnit(tpl.getUnit() == null ? "-" : tpl.getUnit());
        }
        row.setJudgeText(replace(tpl.getJudgeText(), vars));
        row.setAbnormal("异常即处置");
        row.setDisposal(replace(tpl.getDisposal(), vars));
        row.setRecordReq(tpl.getRecordReq() == null ? "" : replace(tpl.getRecordReq(), vars));
        row.setSourceDoc(sourceOf(pkg));
        row.setStatus("DRAFT");
        row.setIsCurrent(1);
        row.setRev(0);
        row.setDeleted(0);
        inspectionMapper.insert(row);
    }

    private void insertPatrol(String docNo, Long equipmentId, Long componentId,
                              TplPackage pkg, TplStd tpl, Map<String, String> vars, int seq) {
        StdPatrol row = new StdPatrol();
        row.setDocNo(docNo);
        row.setVersion("1.0");
        row.setSeqNo(seq);
        row.setEquipmentId(equipmentId);
        row.setComponentId(componentId);
        row.setFmNo(""); // NOT NULL 兜底：模板无上游引用，留待人工补链
        row.setRcmNo("");
        row.setStNo("");
        row.setItemName(tpl.getItemName());
        row.setMeasurePoint(tpl.getItemName() == null ? "" : tpl.getItemName());
        row.setMethod(tpl.getMethod() == null ? "按标准执行" : tpl.getMethod());
        row.setCycleDesc(tpl.getCycleHint() == null ? "" : replace(tpl.getCycleHint(), vars));
        row.setPostId(1L);
        row.setUnit("-");
        row.setTrendJudge(replace(tpl.getJudgeText(), vars));
        row.setDisposal(replace(tpl.getDisposal(), vars));
        row.setRecordReq(tpl.getRecordReq() == null ? "" : replace(tpl.getRecordReq(), vars));
        row.setSourceDoc(sourceOf(pkg));
        row.setStatus("DRAFT");
        row.setIsCurrent(1);
        row.setRev(0);
        row.setDeleted(0);
        patrolMapper.insert(row);
    }

    private void insertLube(String docNo, Long equipmentId, Long componentId,
                            TplPackage pkg, TplStd tpl, Map<String, String> vars, int seq) {
        StdLube row = new StdLube();
        row.setDocNo(docNo);
        row.setVersion("1.0");
        row.setSeqNo(seq);
        row.setEquipmentId(equipmentId);
        row.setComponentId(componentId);
        row.setLubeAttr("LUBE");
        // lube_method 是 GREASE/OIL 等枚举语义，模板的 method 是自然语言 → 放入 refill_method
        row.setLubeMethod(null);
        row.setLubePoint(tpl.getItemName() == null ? "" : tpl.getItemName());
        row.setRefillMethod(tpl.getMethod() == null ? "" : tpl.getMethod());
        row.setOilType("");
        row.setOilLevelStd(replace(tpl.getJudgeText(), vars));
        row.setDisposal(replace(tpl.getDisposal(), vars));
        row.setRecordReq(replace(tpl.getRecordReq(), vars));
        row.setSourceDoc(sourceOf(pkg));
        row.setStatus("DRAFT");
        row.setIsCurrent(1);
        row.setRev(0);
        row.setDeleted(0);
        lubeMapper.insert(row);
    }

    private void insertPm(String docNo, Long equipmentId, Long componentId,
                          TplPackage pkg, TplStd tpl, Map<String, String> vars, int seq) {
        StdPm row = new StdPm();
        row.setDocNo(docNo);
        row.setVersion("1.0");
        row.setSeqNo(seq);
        row.setEquipmentId(equipmentId);
        row.setComponentId(componentId);
        row.setFmNo(""); // PM 正文必填列：模板无上游引用，留待人工补链
        row.setRcmNo("");
        row.setStNo("");
        row.setTaskType("PM");
        row.setTaskName(tpl.getItemName() == null ? "保养任务" : tpl.getItemName());
        row.setTaskContent(replace(tpl.getJudgeText(), vars));
        row.setTriggerType("TIME");
        row.setTriggerValue(null);
        row.setTriggerUnit("");
        row.setStopRequirement("LOTO"); // 枚举语义：NONE/SHORT/STOP/LOTO
        row.setTools("");
        row.setProcessParam("");
        row.setQualityCheck(replace(tpl.getJudgeText(), vars));
        row.setAcceptStd("无异常即通过");
        row.setDisposal(replace(tpl.getDisposal(), vars));
        row.setPostId(1L);
        row.setSafetyReq("LOTO 挂牌；确认无压、防误启动");
        row.setNeedSop("N");
        row.setRecordReq(tpl.getRecordReq() == null ? "" : replace(tpl.getRecordReq(), vars));
        row.setSourceDoc(sourceOf(pkg));
        row.setStatus("DRAFT");
        row.setIsCurrent(1);
        row.setRev(0);
        row.setDeleted(0);
        pmMapper.insert(row);
    }
}
