package com.fmeca.biz.standard.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.mapper.FmRecordMapper;
import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.biz.analysis.rcm.mapper.RcmDecisionMapper;
import com.fmeca.biz.analysis.rcm.mapper.RcmStrategyMapper;
import com.fmeca.biz.release.entity.*;
import com.fmeca.biz.release.mapper.WfApprovalMapper;
import com.fmeca.biz.release.mapper.WfCheckItemMapper;
import com.fmeca.biz.release.mapper.WfIssueMapper;
import com.fmeca.biz.release.mapper.WfReleaseDocMapper;
import com.fmeca.biz.release.service.ReleasePublisher;
import com.fmeca.biz.standard.entity.*;
import com.fmeca.biz.standard.mapper.*;
import com.fmeca.biz.standard.support.StdDocEvent;
import com.fmeca.biz.standard.support.StdDocStatus;
import com.fmeca.biz.standard.service.RouteService;
import com.fmeca.biz.standard.support.StdStateMachine;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 发布快照、版本与影响分析（M4-05）。
 * 快照只 INSERT；唯一允许的 UPDATE 是 superseded_by_version / superseded_at。
 */
@Service
@RequiredArgsConstructor
public class StdPublishService implements ReleasePublisher {

    private static final String CRITERIA_VERSION = "SOD-1.0";   // D2：一期仅全局判据库
    private static final String THRESHOLD_VERSION = "1.0";

    private final StdDocMapper docMapper;
    private final StdInspectionMapper inspectionMapper;
    private final StdPatrolMapper patrolMapper;
    private final StdLubeMapper lubeMapper;
    private final StdPmMapper pmMapper;
    private final StdSopMapper sopMapper;
    private final StdSopStepMapper sopStepMapper;
    private final StdSnapshotMapper snapshotMapper;
    private final WfReleaseDocMapper releaseDocMapper;
    private final WfApprovalMapper approvalMapper;
    private final WfCheckItemMapper checkMapper;
    private final WfIssueMapper issueMapper;
    private final FmRecordMapper fmMapper;
    private final RcmDecisionMapper rcmMapper;
    private final RcmStrategyMapper strategyMapper;
    private final NoGenerator noGenerator;
    private final ObjectMapper objectMapper;
    private final RouteService routeService;

    @Override
    @Audit(bizType = "STD", action = "PUBLISH")
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long batchId, Long approverId) {
        for (WfReleaseDoc link : releaseDocMapper.selectList(new LambdaQueryWrapper<WfReleaseDoc>()
                .eq(WfReleaseDoc::getBatchId, batchId))) {
            StdDoc doc = docMapper.selectOne(new LambdaQueryWrapper<StdDoc>()
                    .eq(StdDoc::getDocNo, link.getDocNo()));
            if (doc == null) throw new BizException("STD_NOT_FOUND", "标准文档不存在：" + link.getDocNo());
            if (!StdDocStatus.PENDING.name().equals(doc.getStatus())) {
                throw new BizException("STD_NOT_PENDING", "仅待评审标准可发布：" + doc.getDocNo());
            }
            LocalDate effective = LocalDate.now();
            StdSnapshot snap = freeze(doc, batchId, approverId, effective);
            AuditContext.bizNo(doc.getDocNo());

            doc.setStatus(StdDocStatus.PUBLISHED.name());
            doc.setEffectiveDate(effective);
            doc.setReleasedInBatch(batchId);
            docMapper.updateById(doc);
            markCurrent(doc.getDocNo(), doc.getCurrentVersion(), "PUBLISHED");

            // 同 doc_no 旧版快照回填替代关系（快照本身不改内容）
            LocalDateTime now = LocalDateTime.now();
            for (StdSnapshot old : snapshotMapper.selectList(new LambdaQueryWrapper<StdSnapshot>()
                    .eq(StdSnapshot::getDocNo, doc.getDocNo())
                    .ne(StdSnapshot::getVersion, doc.getCurrentVersion())
                    .isNull(StdSnapshot::getSupersededByVersion))) {
                old.setSupersededByVersion(doc.getCurrentVersion());
                old.setSupersededAt(now);
                snapshotMapper.updateById(old);
            }
            link.setSnapshotId(snap.getId());
            releaseDocMapper.updateById(link);
        }
    }

    /** 按 02 §7 组装快照；规范化 JSON（key 排序）后 SHA-256 */
    private StdSnapshot freeze(StdDoc doc, Long batchId, Long approverId, LocalDate effective) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("schema", "std-snapshot/1.0");
        snap.put("docNo", doc.getDocNo());
        snap.put("docType", doc.getDocType());
        snap.put("version", doc.getCurrentVersion());
        snap.put("factoryId", doc.getFactoryId());
        snap.put("effectiveDate", effective.toString());
        Map<String, Object> equipment = new LinkedHashMap<>();
        equipment.put("equipmentId", doc.getEquipmentId());
        equipment.put("componentId", doc.getComponentId());
        snap.put("equipment", equipment);

        List<?> rows = rows(doc.getDocType(), doc.getDocNo(), doc.getCurrentVersion());
        snap.put("body", rows.stream().map(this::asMap).toList());

        Map<String, Object> trace = new LinkedHashMap<>();
        if (!rows.isEmpty()) {
            Object first = rows.get(0);
            trace.put("fmNo", read(first, "getFmNo"));
            trace.put("rcmNo", read(first, "getRcmNo"));
            trace.put("stNo", read(first, "getStNo"));
        }
        snap.put("trace", trace);

        Map<String, Object> ref = new LinkedHashMap<>();
        String fmNo = String.valueOf(trace.getOrDefault("fmNo", ""));
        String rcmNo = String.valueOf(trace.getOrDefault("rcmNo", ""));
        String stNo = String.valueOf(trace.getOrDefault("stNo", ""));
        FmRecord fm = one(fmMapper.selectList(new LambdaQueryWrapper<FmRecord>().eq(FmRecord::getFmNo, fmNo)));
        if (fm != null) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("failureMode", fm.getFailureMode());
            m.put("s", fm.getS()); m.put("o", fm.getO()); m.put("d", fm.getD());
            m.put("rpn", fm.getRpn()); m.put("riskLevel", fm.getRiskLevel());
            ref.put("fmea", m);
        }
        RcmDecision rcm = one(rcmMapper.selectList(new LambdaQueryWrapper<RcmDecision>().eq(RcmDecision::getRcmNo, rcmNo)));
        if (rcm != null) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("consequenceType", rcm.getConsequenceType());
            m.put("pfInterval", rcm.getPfInterval());
            m.put("finalStrategy", rcm.getFinalStrategy());
            ref.put("rcm", m);
        }
        RcmStrategy st = one(strategyMapper.selectList(new LambdaQueryWrapper<RcmStrategy>().eq(RcmStrategy::getStNo, stNo)));
        if (st != null) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("taskType", st.getTaskType());
            m.put("cycleUnit", st.getCycleUnit());
            m.put("cycleValue", st.getCycleValue());
            m.put("cycleBasis", st.getCycleBasis());
            ref.put("strategy", m);
        }
        snap.put("refSnapshot", ref);
        snap.put("criteria", Map.of("version", CRITERIA_VERSION));
        snap.put("threshold", Map.of("extreme", 200, "high", 100, "medium", 50, "version", THRESHOLD_VERSION));
        snap.put("approval", approvalMapper.selectList(new LambdaQueryWrapper<WfApproval>()
                .eq(WfApproval::getBatchId, batchId)).stream().map(a -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("discipline", a.getDiscipline());
            m.put("approverId", a.getApproverId());
            m.put("result", a.getResult());
            m.put("opinion", a.getOpinion());
            m.put("at", a.getDecidedAt() == null ? null : a.getDecidedAt().toString());
            return m;
        }).toList());
        snap.put("checks", checkMapper.selectList(new LambdaQueryWrapper<WfCheckItem>()
                .eq(WfCheckItem::getBatchId, batchId)).stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("no", c.getItemNo());
            m.put("result", c.getResult());
            m.put("evidence", c.getEvidence());
            return m;
        }).toList());

        // 先按实际存储格式序列化，再反序列化为 Map 做规范化，确保"存储 JSON → 校验"可复现
        String checksum;
        try {
            String baseJson = writeJson(snap);
            checksum = sha256(canonical(objectMapper.readValue(baseJson, Map.class)));
        } catch (JsonProcessingException e) {
            throw new BizException("JSON_SERIALIZE_FAILED", "快照序列化失败");
        }
        snap.put("checksum", "sha256:" + checksum);

        StdSnapshot entity = new StdSnapshot();
        entity.setDocNo(doc.getDocNo());
        entity.setDocType(doc.getDocType());
        entity.setVersion(doc.getCurrentVersion());
        entity.setSnapshotJson(writeJson(snap));
        entity.setCriteriaVersion(CRITERIA_VERSION);
        entity.setThresholdVersion(THRESHOLD_VERSION);
        entity.setChecksum(checksum);
        entity.setReleaseBatchId(batchId);
        entity.setApprovedBy(approverId == null ? 0L : approverId);
        entity.setApprovedAt(LocalDateTime.now());
        entity.setEffectiveDate(effective);
        entity.setRev(0); entity.setDeleted(0);
        snapshotMapper.insert(entity);
        return entity;
    }

    public List<StdSnapshot> snapshots(String docNo, String version) {
        LambdaQueryWrapper<StdSnapshot> qw = new LambdaQueryWrapper<StdSnapshot>().eq(StdSnapshot::getDocNo, docNo);
        if (version != null && !version.isBlank()) qw.eq(StdSnapshot::getVersion, version);
        return snapshotMapper.selectList(qw.orderByAsc(StdSnapshot::getVersion));
    }

    /** 校验快照 checksum：用同一 ObjectMapper 反序列化并规范化后重算 */
    public boolean verify(Long snapshotId) {
        StdSnapshot snap = snapshotMapper.selectById(snapshotId);
        if (snap == null) throw new BizException("SNAPSHOT_NOT_FOUND", "快照不存在：" + snapshotId);
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> body = objectMapper.readValue(snap.getSnapshotJson(), Map.class);
            body.remove("checksum");
            return sha256(canonical(body)).equals(snap.getChecksum());
        } catch (JsonProcessingException e) {
            throw new BizException("SNAPSHOT_INVALID", "快照 JSON 无法解析");
        }
    }

    /** 从已发布版本生成新草稿版本：当前版本标为非在效，正文复制到新版本 */
    @Audit(bizType = "STD", action = "REVISE")
    @Transactional(rollbackFor = Exception.class)
    public StdDoc revise(Long docId) {
        StdDoc doc = docMapper.selectById(docId);
        if (doc == null) throw new BizException("STD_NOT_FOUND", "标准文档不存在：" + docId);
        if (!StdDocStatus.PUBLISHED.name().equals(doc.getStatus())) {
            throw new BizException("STD_NOT_PUBLISHED", "仅已发布标准可发起修订");
        }
        AuditContext.snapshotBefore(doc);
        AuditContext.bizNo(doc.getDocNo());
        String oldVersion = doc.getCurrentVersion();
        String newVersion = nextVersion(oldVersion);
        doc.setStatus(StdDocStatus.DRAFT.name());
        doc.setCurrentVersion(newVersion);
        docMapper.updateById(doc);

        switch (doc.getDocType()) {
            case "INSPECT" -> {
                List<StdInspection> rows = inspectionMapper.selectList(new LambdaQueryWrapper<StdInspection>()
                        .eq(StdInspection::getDocNo, doc.getDocNo()).eq(StdInspection::getVersion, oldVersion));
                for (StdInspection row : rows) {
                    row.setIsCurrent(0); row.setStatus("OBSOLETE");
                    inspectionMapper.updateById(row);
                    StdInspection copy = new StdInspection();
                    copy.setFactoryId(row.getFactoryId());
                    copy.setDocNo(row.getDocNo()); copy.setVersion(newVersion); copy.setSeqNo(row.getSeqNo());
                    copy.setEquipmentId(row.getEquipmentId()); copy.setComponentId(row.getComponentId());
                    copy.setFmNo(row.getFmNo()); copy.setRcmNo(row.getRcmNo()); copy.setStNo(row.getStNo());
                    copy.setItemName(row.getItemName()); copy.setMethod(row.getMethod());
                    copy.setMeasurePos(row.getMeasurePos()); copy.setTiming(row.getTiming());
                    copy.setCycleDesc(row.getCycleDesc()); copy.setPostId(row.getPostId());
                    copy.setJudgeType(row.getJudgeType()); copy.setLowerLimit(row.getLowerLimit());
                    copy.setUpperLimit(row.getUpperLimit()); copy.setUnit(row.getUnit());
                    copy.setJudgeText(row.getJudgeText()); copy.setAbnormal(row.getAbnormal());
                    copy.setDisposal(row.getDisposal()); copy.setRecordReq(row.getRecordReq());
                    copy.setSafetyNote(row.getSafetyNote()); copy.setSourceDoc(row.getSourceDoc());
                    copy.setVerifyMetric(row.getVerifyMetric()); copy.setStatus("DRAFT");
                    copy.setIsCurrent(1); copy.setRev(0); copy.setDeleted(0);
                    inspectionMapper.insert(copy);
                }
            }
            case "PATROL" -> {
                List<StdPatrol> rows = patrolMapper.selectList(new LambdaQueryWrapper<StdPatrol>()
                        .eq(StdPatrol::getDocNo, doc.getDocNo()).eq(StdPatrol::getVersion, oldVersion));
                for (StdPatrol row : rows) {
                    row.setIsCurrent(0); row.setStatus("OBSOLETE"); patrolMapper.updateById(row);
                    StdPatrol copy = new StdPatrol();
                    copy.setFactoryId(row.getFactoryId());
                    copy.setDocNo(row.getDocNo()); copy.setVersion(newVersion); copy.setSeqNo(row.getSeqNo());
                    copy.setEquipmentId(row.getEquipmentId()); copy.setComponentId(row.getComponentId());
                    copy.setFmNo(row.getFmNo()); copy.setRcmNo(row.getRcmNo()); copy.setStNo(row.getStNo());
                    copy.setItemName(row.getItemName()); copy.setMeasurePoint(row.getMeasurePoint());
                    copy.setMethod(row.getMethod()); copy.setRunCondition(row.getRunCondition());
                    copy.setCycleDesc(row.getCycleDesc()); copy.setPostId(row.getPostId());
                    copy.setNormalLow(row.getNormalLow()); copy.setNormalHigh(row.getNormalHigh());
                    copy.setWarnValue(row.getWarnValue()); copy.setStopValue(row.getStopValue());
                    copy.setUnit(row.getUnit()); copy.setTrendJudge(row.getTrendJudge());
                    copy.setDisposal(row.getDisposal()); copy.setRecordReq(row.getRecordReq());
                    copy.setSourceDoc(row.getSourceDoc()); copy.setVerifyMetric(row.getVerifyMetric());
                    copy.setStatus("DRAFT"); copy.setIsCurrent(1); copy.setRev(0); copy.setDeleted(0);
                    patrolMapper.insert(copy);
                }
            }
            case "LUBE" -> {
                List<StdLube> rows = lubeMapper.selectList(new LambdaQueryWrapper<StdLube>()
                        .eq(StdLube::getDocNo, doc.getDocNo()).eq(StdLube::getVersion, oldVersion));
                for (StdLube row : rows) {
                    row.setIsCurrent(0); row.setStatus("OBSOLETE"); lubeMapper.updateById(row);
                    StdLube copy = new StdLube();
                    copy.setFactoryId(row.getFactoryId());
                    copy.setDocNo(row.getDocNo()); copy.setVersion(newVersion); copy.setSeqNo(row.getSeqNo());
                    copy.setEquipmentId(row.getEquipmentId()); copy.setComponentId(row.getComponentId());
                    copy.setLubeAttr(row.getLubeAttr()); copy.setLubeMethod(row.getLubeMethod());
                    copy.setLubePoint(row.getLubePoint()); copy.setOilType(row.getOilType());
                    copy.setOilBrand(row.getOilBrand()); copy.setOilSpec(row.getOilSpec());
                    copy.setFirstFill(row.getFirstFill()); copy.setRefillCycle(row.getRefillCycle());
                    copy.setRefillQty(row.getRefillQty()); copy.setRefillUnit(row.getRefillUnit());
                    copy.setRefillMethod(row.getRefillMethod()); copy.setOilLevelStd(row.getOilLevelStd());
                    copy.setChangeCycle(row.getChangeCycle()); copy.setChangeQty(row.getChangeQty());
                    copy.setChangeMethod(row.getChangeMethod()); copy.setOwnerId(row.getOwnerId());
                    copy.setCheckConfirm(row.getCheckConfirm()); copy.setDisposal(row.getDisposal());
                    copy.setRecordReq(row.getRecordReq()); copy.setWasteDisposal(row.getWasteDisposal());
                    copy.setSourceDoc(row.getSourceDoc()); copy.setFmNo(row.getFmNo());
                    copy.setRcmNo(row.getRcmNo()); copy.setStNo(row.getStNo());
                    copy.setVerifyMetric(row.getVerifyMetric()); copy.setCompleteness(row.getCompleteness());
                    copy.setStatus("DRAFT"); copy.setIsCurrent(1); copy.setRev(0); copy.setDeleted(0);
                    lubeMapper.insert(copy);
                }
            }
            case "PM" -> {
                List<StdPm> rows = pmMapper.selectList(new LambdaQueryWrapper<StdPm>()
                        .eq(StdPm::getDocNo, doc.getDocNo()).eq(StdPm::getVersion, oldVersion));
                for (StdPm row : rows) {
                    row.setIsCurrent(0); row.setStatus("OBSOLETE"); pmMapper.updateById(row);
                    StdPm copy = new StdPm();
                    copy.setFactoryId(row.getFactoryId());
                    copy.setDocNo(row.getDocNo()); copy.setVersion(newVersion); copy.setSeqNo(row.getSeqNo());
                    copy.setEquipmentId(row.getEquipmentId()); copy.setComponentId(row.getComponentId());
                    copy.setFmNo(row.getFmNo()); copy.setRcmNo(row.getRcmNo()); copy.setStNo(row.getStNo());
                    copy.setTaskType(row.getTaskType()); copy.setTaskName(row.getTaskName());
                    copy.setTaskContent(row.getTaskContent()); copy.setTriggerType(row.getTriggerType());
                    copy.setTriggerValue(row.getTriggerValue()); copy.setTriggerUnit(row.getTriggerUnit());
                    copy.setStopRequirement(row.getStopRequirement()); copy.setTools(row.getTools());
                    copy.setProcessParam(row.getProcessParam()); copy.setQualityCheck(row.getQualityCheck());
                    copy.setAcceptStd(row.getAcceptStd()); copy.setDisposal(row.getDisposal());
                    copy.setPostId(row.getPostId()); copy.setSafetyReq(row.getSafetyReq());
                    copy.setNeedSop(row.getNeedSop()); copy.setSopDocNo(row.getSopDocNo());
                    copy.setRecordReq(row.getRecordReq()); copy.setSourceDoc(row.getSourceDoc());
                    copy.setStatus("DRAFT"); copy.setIsCurrent(1); copy.setRev(0); copy.setDeleted(0);
                    pmMapper.insert(copy);
                }
            }
            case "SOP" -> reviseSop(doc, oldVersion, newVersion);
            default -> throw new BizException("STD_TYPE_INVALID", "未知标准类型：" + doc.getDocType());
        }
        return doc;
    }

    private void reviseSop(StdDoc doc, String oldVersion, String newVersion) {
        StdSop old = sopMapper.selectOne(new LambdaQueryWrapper<StdSop>()
                .eq(StdSop::getDocNo, doc.getDocNo()).eq(StdSop::getVersion, oldVersion));
        if (old == null) return;
        old.setIsCurrent(0); old.setStatus("OBSOLETE"); sopMapper.updateById(old);
        StdSop copy = new StdSop();
        copy.setFactoryId(old.getFactoryId());
        copy.setDocNo(old.getDocNo()); copy.setVersion(newVersion); copy.setPmDocNo(old.getPmDocNo());
        copy.setEquipmentId(old.getEquipmentId()); copy.setSopTitle(old.getSopTitle());
        copy.setStatus("DRAFT"); copy.setIsCurrent(1); copy.setRev(0); copy.setDeleted(0);
        sopMapper.insert(copy);
        for (StdSopStep step : sopStepMapper.selectList(new LambdaQueryWrapper<StdSopStep>()
                .eq(StdSopStep::getSopId, old.getId()))) {
            StdSopStep sc = new StdSopStep();
            sc.setFactoryId(step.getFactoryId());
            sc.setSopId(copy.getId()); sc.setDocNo(step.getDocNo()); sc.setVersion(newVersion);
            sc.setStepNo(step.getStepNo()); sc.setPreparation(step.getPreparation());
            sc.setActivity(step.getActivity()); sc.setKeyPoint(step.getKeyPoint());
            sc.setProcessParam(step.getProcessParam()); sc.setTools(step.getTools());
            sc.setQualityCheck(step.getQualityCheck()); sc.setAcceptStd(step.getAcceptStd());
            sc.setDisposal(step.getDisposal()); sc.setSafetyNote(step.getSafetyNote());
            sc.setRecordReq(step.getRecordReq()); sc.setPostId(step.getPostId());
            sc.setRefDrawing(step.getRefDrawing()); sc.setRev(0); sc.setDeleted(0);
            sopStepMapper.insert(sc);
        }
    }

    @Audit(bizType = "STD", action = "OBSOLETE")
    @Transactional(rollbackFor = Exception.class)
    public StdDoc obsolete(Long docId) {
        StdDoc doc = docMapper.selectById(docId);
        if (doc == null) throw new BizException("STD_NOT_FOUND", "标准文档不存在：" + docId);
        AuditContext.snapshotBefore(doc);
        AuditContext.bizNo(doc.getDocNo());
        doc.setStatus(StdStateMachine.next(StdDocStatus.valueOf(doc.getStatus()), StdDocEvent.OBSOLETE).name());
        docMapper.updateById(doc);
        return doc;
    }

    /** 上游修订影响分析：只写 RV- 待复核问题，不改已发布内容（BR-6.6.3） */
    @Audit(bizType = "RV", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public List<Map<String, Object>> impact(String fmNo, String rcmNo, String stNo) {
        List<Map<String, Object>> result = new ArrayList<>();
        String ref = fmNo != null ? fmNo : (rcmNo != null ? rcmNo : stNo);
        if (ref == null || ref.isBlank()) return result;
        impactQuery(inspectionMapper.selectList(new LambdaQueryWrapper<StdInspection>()
                .eq(StdInspection::getStatus, "PUBLISHED")
                .and(w -> w.eq(fmNo != null, StdInspection::getFmNo, fmNo)
                        .or().eq(rcmNo != null, StdInspection::getRcmNo, rcmNo)
                        .or().eq(stNo != null, StdInspection::getStNo, stNo))), result, ref);
        impactQuery(patrolMapper.selectList(new LambdaQueryWrapper<StdPatrol>()
                .eq(StdPatrol::getStatus, "PUBLISHED")
                .and(w -> w.eq(fmNo != null, StdPatrol::getFmNo, fmNo)
                        .or().eq(rcmNo != null, StdPatrol::getRcmNo, rcmNo)
                        .or().eq(stNo != null, StdPatrol::getStNo, stNo))), result, ref);
        impactQuery(lubeMapper.selectList(new LambdaQueryWrapper<StdLube>()
                .eq(StdLube::getStatus, "PUBLISHED")
                .and(w -> w.eq(fmNo != null, StdLube::getFmNo, fmNo)
                        .or().eq(rcmNo != null, StdLube::getRcmNo, rcmNo)
                        .or().eq(stNo != null, StdLube::getStNo, stNo))), result, ref);
        impactQuery(pmMapper.selectList(new LambdaQueryWrapper<StdPm>()
                .eq(StdPm::getStatus, "PUBLISHED")
                .and(w -> w.eq(fmNo != null, StdPm::getFmNo, fmNo)
                        .or().eq(rcmNo != null, StdPm::getRcmNo, rcmNo)
                        .or().eq(stNo != null, StdPm::getStNo, stNo))), result, ref);
        // 路线反查（M6-04）：命中标准的路线项同样标待复核（BR-6.6.3 同口径），仅已发布路线计入
        int routeCnt = 0;
        for (Map<String, Object> hit : List.copyOf(result)) {
            for (Map<String, Object> r : routeService.routesOfStd(String.valueOf(hit.get("docNo")))) {
                if (!"PUBLISHED".equals(r.get("status"))) continue;
                r.put("stdDocNo", hit.get("docNo"));
                r.put("ref", ref);
                result.add(r);
                routeCnt++;
            }
        }
        long exists = issueMapper.selectCount(new LambdaQueryWrapper<WfIssue>()
                .like(WfIssue::getIssueDesc, ref)
                .in(WfIssue::getStatus, List.of("OPEN", "FIXING")));
        if (!result.isEmpty() && exists == 0) {
            WfIssue issue = new WfIssue();
            issue.setIssueNo(noGenerator.next(SeqKey.RV, null));
            issue.setIssueDesc(routeCnt > 0
                    ? "上游变更待复核：" + ref + "（影响 " + (result.size() - routeCnt) + " 份已发布标准，另涉及 " + routeCnt + " 条路线待复核）"
                    : "上游变更待复核：" + ref + "（影响 " + result.size() + " 份已发布标准）");
            issue.setImpact(result.stream().map(r -> String.valueOf(r.get("docNo"))).reduce((a, b) -> a + "," + b).orElse(""));
            issue.setStatus("OPEN");
            issue.setRev(0); issue.setDeleted(0);
            issueMapper.insert(issue);
            AuditContext.bizNo(issue.getIssueNo());
        }
        return result;
    }

    private void impactQuery(List<?> rows, List<Map<String, Object>> out, String ref) {
        for (Object row : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("docNo", read(row, "getDocNo"));
            m.put("docType", row.getClass().getSimpleName().replace("Std", "").toUpperCase());
            m.put("version", read(row, "getVersion"));
            m.put("status", read(row, "getStatus"));
            m.put("ref", ref);
            out.add(m);
        }
    }

    private List<?> rows(String docType, String docNo, String version) {
        return switch (docType) {
            case "INSPECT" -> inspectionMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<StdInspection>()
                    .eq("doc_no", docNo).eq("version", version).orderByAsc("seq_no"));
            case "PATROL" -> patrolMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<StdPatrol>()
                    .eq("doc_no", docNo).eq("version", version).orderByAsc("seq_no"));
            case "LUBE" -> lubeMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<StdLube>()
                    .eq("doc_no", docNo).eq("version", version).orderByAsc("seq_no"));
            case "PM" -> pmMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<StdPm>()
                    .eq("doc_no", docNo).eq("version", version).orderByAsc("seq_no"));
            case "SOP" -> sopStepMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<StdSopStep>()
                    .eq("doc_no", docNo).eq("version", version).orderByAsc("step_no"));
            default -> List.of();
        };
    }

    private void markCurrent(String docNo, String currentVersion, String status) {
        String obsolete = "OBSOLETE";
        for (StdInspection r : inspectionMapper.selectList(new LambdaQueryWrapper<StdInspection>()
                .eq(StdInspection::getDocNo, docNo))) {
            r.setIsCurrent(currentVersion.equals(r.getVersion()) ? 1 : 0);
            r.setStatus(currentVersion.equals(r.getVersion()) ? status : obsolete);
            inspectionMapper.updateById(r);
        }
        for (StdPatrol r : patrolMapper.selectList(new LambdaQueryWrapper<StdPatrol>()
                .eq(StdPatrol::getDocNo, docNo))) {
            r.setIsCurrent(currentVersion.equals(r.getVersion()) ? 1 : 0);
            r.setStatus(currentVersion.equals(r.getVersion()) ? status : obsolete);
            patrolMapper.updateById(r);
        }
        for (StdLube r : lubeMapper.selectList(new LambdaQueryWrapper<StdLube>()
                .eq(StdLube::getDocNo, docNo))) {
            r.setIsCurrent(currentVersion.equals(r.getVersion()) ? 1 : 0);
            r.setStatus(currentVersion.equals(r.getVersion()) ? status : obsolete);
            lubeMapper.updateById(r);
        }
        for (StdPm r : pmMapper.selectList(new LambdaQueryWrapper<StdPm>()
                .eq(StdPm::getDocNo, docNo))) {
            r.setIsCurrent(currentVersion.equals(r.getVersion()) ? 1 : 0);
            r.setStatus(currentVersion.equals(r.getVersion()) ? status : obsolete);
            pmMapper.updateById(r);
        }
        for (StdSop r : sopMapper.selectList(new LambdaQueryWrapper<StdSop>()
                .eq(StdSop::getDocNo, docNo))) {
            r.setIsCurrent(currentVersion.equals(r.getVersion()) ? 1 : 0);
            r.setStatus(currentVersion.equals(r.getVersion()) ? status : obsolete);
            sopMapper.updateById(r);
        }
    }

    private String nextVersion(String current) {
        String head = current == null ? "1" : current.split("\\.")[0];
        try {
            return (Integer.parseInt(head) + 1) + ".0";
        } catch (NumberFormatException e) {
            return "2.0";
        }
    }

    private <T> T one(List<T> list) {
        return list == null || list.isEmpty() ? null : list.get(0);
    }

    private Map<String, Object> asMap(Object entity) {
        return objectMapper.convertValue(entity, Map.class);
    }

    private Object read(Object bean, String getter) {
        try {
            return bean.getClass().getMethod(getter).invoke(bean);
        } catch (Exception e) {
            return null;
        }
    }

    private String canonical(Object value) {
        try {
            return objectMapper.copy()
                    .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                    .writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new BizException("JSON_SERIALIZE_FAILED", "快照序列化失败");
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new BizException("JSON_SERIALIZE_FAILED", "快照序列化失败");
        }
    }

    private String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new BizException("CHECKSUM_FAILED", "SHA-256 不可用");
        }
    }
}
