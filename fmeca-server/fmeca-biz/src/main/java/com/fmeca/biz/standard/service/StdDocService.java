package com.fmeca.biz.standard.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.biz.analysis.rcm.mapper.RcmDecisionMapper;
import com.fmeca.biz.analysis.rcm.mapper.RcmStrategyMapper;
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
import com.fmeca.biz.standard.support.StdDocStatus;
import com.fmeca.biz.standard.support.StdDocEvent;
import com.fmeca.biz.standard.support.StdStateMachine;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import com.fmeca.framework.validation.ValidationException;
import com.fmeca.framework.validation.ValidationResult;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.ValidatorRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 维护标准（M4-02）：策略派生标准草稿、四类正文 CRUD、可执行性校验与状态提交。
 * 已发布正文不可直接编辑，必须走 M4-05 的修订版流程。
 */
@Service
@RequiredArgsConstructor
public class StdDocService {

    private final StdDocMapper docMapper;
    private final StdInspectionMapper inspectionMapper;
    private final StdPatrolMapper patrolMapper;
    private final StdLubeMapper lubeMapper;
    private final StdPmMapper pmMapper;
    private final RcmStrategyMapper strategyMapper;
    private final RcmDecisionMapper rcmMapper;
    private final NoGenerator noGenerator;
    private final ValidatorRegistry validatorRegistry;

    public List<StdDoc> list(Long equipmentId, String docType, String status) {
        LambdaQueryWrapper<StdDoc> qw = new LambdaQueryWrapper<>();
        if (equipmentId != null) qw.eq(StdDoc::getEquipmentId, equipmentId);
        if (docType != null && !docType.isBlank()) qw.eq(StdDoc::getDocType, docType.trim().toUpperCase());
        if (status != null && !status.isBlank()) qw.eq(StdDoc::getStatus, status.trim().toUpperCase());
        qw.orderByAsc(StdDoc::getDocNo);
        return docMapper.selectList(qw);
    }

    public List<StdDoc> equipmentView(Long equipmentId) {
        return list(equipmentId, null, null);
    }

    public StdDoc get(Long id) {
        StdDoc doc = docMapper.selectById(id);
        if (doc == null) throw new BizException("STD_NOT_FOUND", "标准文档不存在：" + id);
        return doc;
    }

    public StdDoc getByDocNo(String docNo) {
        StdDoc doc = docMapper.selectOne(new LambdaQueryWrapper<StdDoc>().eq(StdDoc::getDocNo, docNo));
        if (doc == null) throw new BizException("STD_NOT_FOUND", "标准文档不存在：" + docNo);
        return doc;
    }

    /** 一设备一页 / 单文档正文汇总（只读） */
    public Map<String, Object> items(String docNo, String version) {
        StdDoc doc = getByDocNo(docNo);
        String ver = version == null || version.isBlank() ? doc.getCurrentVersion() : version;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("doc", doc);
        result.put("rows", rows(doc.getDocType(), docNo, ver));
        return result;
    }

    public List<?> rows(String docType, String docNo, String version) {
        return switch (docType) {
            case "INSPECT" -> inspectionMapper.selectList(itemQuery(docNo, version));
            case "PATROL" -> patrolMapper.selectList(itemQuery(docNo, version));
            case "LUBE" -> lubeMapper.selectList(itemQuery(docNo, version));
            case "PM" -> pmMapper.selectList(itemQuery(docNo, version));
            default -> List.of();
        };
    }

    private <T> QueryWrapper<T> itemQuery(String docNo, String version) {
        return new QueryWrapper<T>()
                .eq("doc_no", docNo)
                .eq(version != null, "version", version)
                .orderByAsc("seq_no");
    }

    /** 从 APPROVED 策略一键派生标准草稿（FR-6.5） */
    @Audit(bizType = "STD", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public StdDoc createFromStrategy(Long stId) {
        RcmStrategy st = strategyMapper.selectById(stId);
        if (st == null) throw new BizException("STRATEGY_NOT_FOUND", "策略不存在：" + stId);
        if (!"APPROVED".equals(st.getStatus())) {
            throw new BizException("STRATEGY_NOT_APPROVED", "仅已批准策略可派生维护标准");
        }
        for (String table : List.of("INSPECT", "PATROL", "LUBE", "PM")) {
            if (existsByStNo(table, st.getStNo())) {
                throw new BizException("STD_ALREADY_EXISTS", "该策略已派生标准：" + st.getStNo());
            }
        }
        RcmDecision rcm = st.getRcmId() == null ? null : rcmMapper.selectById(st.getRcmId());
        String docType = mapDocType(st.getTaskType());
        SeqKey key = switch (docType) {
            case "INSPECT" -> SeqKey.SP;
            case "PATROL" -> SeqKey.PT;
            case "LUBE" -> SeqKey.LUB;
            default -> SeqKey.PM;
        };
        Long ownerPost = st.getPostId() == null ? 1L : st.getPostId(); // 策略未指定岗位时取默认岗位 1
        StdDoc doc = new StdDoc();
        doc.setDocNo(noGenerator.next(key, null));
        doc.setDocType(docType);
        doc.setEquipmentId(st.getEquipmentId());
        doc.setComponentId(rcm == null ? null : rcm.getComponentId());
        doc.setTitle(st.getTaskName() == null || st.getTaskName().isBlank() ? "维护标准" : st.getTaskName());
        doc.setCurrentVersion("1.0");
        doc.setStatus(StdDocStatus.DRAFT.name());
        doc.setOwnerPostId(ownerPost);
        doc.setRev(0);
        doc.setDeleted(0);
        docMapper.insert(doc);
        AuditContext.bizNo(doc.getDocNo());

        String cycle = String.valueOf(st.getCycleValue() == null ? BigDecimal.ONE : st.getCycleValue())
                + (st.getCycleUnit() == null ? "" : st.getCycleUnit());
        String source = "RCM 策略 " + st.getStNo();
        switch (docType) {
            case "INSPECT" -> {
                StdInspection row = new StdInspection();
                row.setDocNo(doc.getDocNo()); row.setVersion("1.0"); row.setSeqNo(1);
                row.setEquipmentId(st.getEquipmentId());
                row.setComponentId(doc.getComponentId());
                row.setFmNo(st.getFmNo()); row.setRcmNo(st.getRcmNo()); row.setStNo(st.getStNo());
                row.setItemName(doc.getTitle()); row.setMethod("按策略执行");
                row.setMeasurePos(st.getTargetPoint() == null ? "" : st.getTargetPoint());
                row.setTiming(st.getCycleUnit() == null ? "" : st.getCycleUnit());
                row.setCycleDesc(cycle); row.setPostId(ownerPost);
                row.setJudgeType("QUALITATIVE"); row.setJudgeText("按性能标准判定");
                row.setAbnormal("异常即处置"); row.setDisposal("记录异常并上报设备工程师");
                row.setRecordReq("记录执行结果与测量值"); row.setSourceDoc(source);
                row.setStatus("DRAFT"); row.setIsCurrent(1); row.setRev(0); row.setDeleted(0);
                inspectionMapper.insert(row);
            }
            case "PATROL" -> {
                StdPatrol row = new StdPatrol();
                row.setDocNo(doc.getDocNo()); row.setVersion("1.0"); row.setSeqNo(1);
                row.setEquipmentId(st.getEquipmentId());
                row.setComponentId(doc.getComponentId());
                row.setFmNo(st.getFmNo()); row.setRcmNo(st.getRcmNo()); row.setStNo(st.getStNo());
                row.setItemName(doc.getTitle());
                row.setMeasurePoint(st.getTargetPoint() == null ? "" : st.getTargetPoint());
                row.setMethod("巡检"); row.setRunCondition("运行中"); row.setCycleDesc(cycle);
                row.setPostId(ownerPost); row.setUnit("");
                row.setTrendJudge("按性能标准判定趋势"); row.setDisposal("记录异常并上报设备工程师");
                row.setRecordReq("记录测点读数与状态"); row.setSourceDoc(source);
                row.setStatus("DRAFT"); row.setIsCurrent(1); row.setRev(0); row.setDeleted(0);
                patrolMapper.insert(row);
            }
            case "LUBE" -> {
                StdLube row = new StdLube();
                row.setDocNo(doc.getDocNo()); row.setVersion("1.0"); row.setSeqNo(1);
                row.setEquipmentId(st.getEquipmentId()); row.setComponentId(doc.getComponentId());
                row.setLubeAttr("LUBE"); row.setLubeMethod("OTHER");
                row.setLubePoint(st.getTargetPoint() == null ? "" : st.getTargetPoint());
                row.setRefillCycle(cycle); row.setSourceDoc(source);
                row.setFmNo(st.getFmNo()); row.setRcmNo(st.getRcmNo()); row.setStNo(st.getStNo());
                row.setOwnerId(ownerPost);
                row.setCompleteness(computeLubeCompleteness(row));
                row.setStatus("DRAFT"); row.setIsCurrent(1); row.setRev(0); row.setDeleted(0);
                lubeMapper.insert(row);
            }
            default -> {
                StdPm row = new StdPm();
                row.setDocNo(doc.getDocNo()); row.setVersion("1.0"); row.setSeqNo(1);
                row.setEquipmentId(st.getEquipmentId()); row.setComponentId(doc.getComponentId());
                row.setFmNo(st.getFmNo()); row.setRcmNo(st.getRcmNo()); row.setStNo(st.getStNo());
                row.setTaskType(st.getTaskType()); row.setTaskName(doc.getTitle());
                row.setTaskContent("按策略要求执行维护任务");
                row.setTriggerType(mapTrigger(st.getCycleUnit())); row.setTriggerValue(st.getCycleValue());
                row.setTriggerUnit(st.getCycleUnit()); row.setStopRequirement("NONE");
                row.setQualityCheck("按标准检查执行结果"); row.setAcceptStd("满足设备性能标准");
                row.setDisposal("发现异常立即上报并记录"); row.setPostId(ownerPost);
                row.setSafetyReq("按现场安全规程执行"); row.setNeedSop("N");
                row.setRecordReq("记录执行时间、结果、异常"); row.setSourceDoc(source);
                row.setStatus("DRAFT"); row.setIsCurrent(1); row.setRev(0); row.setDeleted(0);
                pmMapper.insert(row);
            }
        }
        return doc;
    }

    private boolean existsByStNo(String docType, String stNo) {
        return switch (docType) {
            case "INSPECT" -> inspectionMapper.selectOne(new LambdaQueryWrapper<StdInspection>()
                    .eq(StdInspection::getStNo, stNo)) != null;
            case "PATROL" -> patrolMapper.selectOne(new LambdaQueryWrapper<StdPatrol>()
                    .eq(StdPatrol::getStNo, stNo)) != null;
            case "LUBE" -> lubeMapper.selectOne(new LambdaQueryWrapper<StdLube>()
                    .eq(StdLube::getStNo, stNo)) != null;
            default -> pmMapper.selectOne(new LambdaQueryWrapper<StdPm>()
                    .eq(StdPm::getStNo, stNo)) != null;
        };
    }

    private String mapDocType(String taskType) {
        if (taskType == null) return "PM";
        return switch (taskType) {
            case "PERIODIC_INSPECT", "STATE_MON", "HIDDEN_TEST" -> "INSPECT";
            case "LUBE" -> "LUBE";
            default -> "PM";
        };
    }

    private String mapTrigger(String unit) {
        if (unit == null) return "TIME";
        return switch (unit) {
            case "RUN_HOUR" -> "RUN_HOUR";
            case "CYCLE_COUNT" -> "CYCLE_COUNT";
            case "STATE", "EVENT" -> "STATE";
            default -> "TIME";
        };
    }

    @Audit(bizType = "STD", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public StdDoc updateDoc(Long id, StdDoc body) {
        StdDoc old = get(id);
        ensureEditable(old);
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getDocNo());
        old.setTitle(body.getTitle() == null ? old.getTitle() : body.getTitle());
        old.setOwnerPostId(body.getOwnerPostId() == null ? old.getOwnerPostId() : body.getOwnerPostId());
        old.setRemark(body.getRemark() == null ? old.getRemark() : body.getRemark());
        docMapper.updateById(old);
        return old;
    }

    @Audit(bizType = "STD", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public StdInspection saveInspection(StdInspection body) {
        StdDoc doc = getByDocNo(body.getDocNo());
        ensureEditable(doc);
        if (body.getVersion() == null || body.getVersion().isBlank()) body.setVersion(doc.getCurrentVersion());
        if (body.getId() == null) {
            body.setId(null);
            body.setSeqNo(nextInspectionSeq(body.getDocNo(), body.getVersion()));
            body.setStatus("DRAFT"); body.setIsCurrent(1); body.setRev(0); body.setDeleted(0);
        } else {
            StdInspection old = inspectionMapper.selectById(body.getId());
            if (old == null) throw new BizException("STD_ITEM_NOT_FOUND", "点检项不存在");
            AuditContext.snapshotBefore(old);
            body.setFactoryId(old.getFactoryId()); body.setStatus(old.getStatus());
            body.setIsCurrent(old.getIsCurrent()); body.setRev(old.getRev()); body.setDeleted(0);
        }
        validate(body, ValidatorGroup.SAVE);
        AuditContext.bizNo(body.getDocNo());
        if (body.getId() == null) inspectionMapper.insert(body); else inspectionMapper.updateById(body);
        return body;
    }

    @Audit(bizType = "STD", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public StdPatrol savePatrol(StdPatrol body) {
        StdDoc doc = getByDocNo(body.getDocNo());
        ensureEditable(doc);
        if (body.getVersion() == null || body.getVersion().isBlank()) body.setVersion(doc.getCurrentVersion());
        if (body.getId() == null) {
            body.setId(null);
            body.setSeqNo(nextPatrolSeq(body.getDocNo(), body.getVersion()));
            body.setStatus("DRAFT"); body.setIsCurrent(1); body.setRev(0); body.setDeleted(0);
        } else {
            StdPatrol old = patrolMapper.selectById(body.getId());
            if (old == null) throw new BizException("STD_ITEM_NOT_FOUND", "巡检项不存在");
            AuditContext.snapshotBefore(old);
            body.setFactoryId(old.getFactoryId()); body.setStatus(old.getStatus());
            body.setIsCurrent(old.getIsCurrent()); body.setRev(old.getRev()); body.setDeleted(0);
        }
        validate(body, ValidatorGroup.SAVE);
        AuditContext.bizNo(body.getDocNo());
        if (body.getId() == null) patrolMapper.insert(body); else patrolMapper.updateById(body);
        return body;
    }

    @Audit(bizType = "STD", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public StdLube saveLube(StdLube body) {
        StdDoc doc = getByDocNo(body.getDocNo());
        ensureEditable(doc);
        if (body.getVersion() == null || body.getVersion().isBlank()) body.setVersion(doc.getCurrentVersion());
        if (body.getId() == null) {
            body.setId(null);
            body.setSeqNo(nextLubeSeq(body.getDocNo(), body.getVersion()));
            body.setStatus("DRAFT"); body.setIsCurrent(1); body.setRev(0); body.setDeleted(0);
        } else {
            StdLube old = lubeMapper.selectById(body.getId());
            if (old == null) throw new BizException("STD_ITEM_NOT_FOUND", "润滑点不存在");
            AuditContext.snapshotBefore(old);
            body.setFactoryId(old.getFactoryId()); body.setStatus(old.getStatus());
            body.setIsCurrent(old.getIsCurrent()); body.setRev(old.getRev()); body.setDeleted(0);
        }
        body.setCompleteness(computeLubeCompleteness(body));
        validate(body, ValidatorGroup.SAVE);
        AuditContext.bizNo(body.getDocNo());
        if (body.getId() == null) lubeMapper.insert(body); else lubeMapper.updateById(body);
        return body;
    }

    @Audit(bizType = "STD", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public StdPm savePm(StdPm body) {
        StdDoc doc = getByDocNo(body.getDocNo());
        ensureEditable(doc);
        if (body.getVersion() == null || body.getVersion().isBlank()) body.setVersion(doc.getCurrentVersion());
        if (body.getId() == null) {
            body.setId(null);
            body.setSeqNo(nextPmSeq(body.getDocNo(), body.getVersion()));
            body.setStatus("DRAFT"); body.setIsCurrent(1); body.setRev(0); body.setDeleted(0);
        } else {
            StdPm old = pmMapper.selectById(body.getId());
            if (old == null) throw new BizException("STD_ITEM_NOT_FOUND", "保养项不存在");
            AuditContext.snapshotBefore(old);
            body.setFactoryId(old.getFactoryId()); body.setStatus(old.getStatus());
            body.setIsCurrent(old.getIsCurrent()); body.setRev(old.getRev()); body.setDeleted(0);
        }
        validate(body, ValidatorGroup.SAVE);
        AuditContext.bizNo(body.getDocNo());
        if (body.getId() == null) pmMapper.insert(body); else pmMapper.updateById(body);
        return body;
    }

    @Audit(bizType = "STD", action = "DELETE")
    @Transactional(rollbackFor = Exception.class)
    public void deleteItem(String docType, Long itemId) {
        StdDoc doc = getByDocNo(itemDocNo(docType, itemId));
        ensureEditable(doc);
        AuditContext.bizNo(doc.getDocNo());
        switch (docType) {
            case "INSPECT" -> {
                StdInspection row = inspectionMapper.selectById(itemId);
                if (row == null) return;
                AuditContext.snapshotBefore(row);
                inspectionMapper.deleteById(itemId);
                renumberInspections(row.getDocNo(), row.getVersion());
            }
            case "PATROL" -> {
                StdPatrol row = patrolMapper.selectById(itemId);
                if (row == null) return;
                AuditContext.snapshotBefore(row);
                patrolMapper.deleteById(itemId);
                renumberPatrols(row.getDocNo(), row.getVersion());
            }
            case "LUBE" -> {
                StdLube row = lubeMapper.selectById(itemId);
                if (row == null) return;
                AuditContext.snapshotBefore(row);
                lubeMapper.deleteById(itemId);
                renumberLubes(row.getDocNo(), row.getVersion());
            }
            case "PM" -> {
                StdPm row = pmMapper.selectById(itemId);
                if (row == null) return;
                AuditContext.snapshotBefore(row);
                pmMapper.deleteById(itemId);
                renumberPms(row.getDocNo(), row.getVersion());
            }
            default -> throw new BizException("STD_TYPE_INVALID", "未知标准类型：" + docType);
        }
    }

    private String itemDocNo(String docType, Long itemId) {
        return switch (docType) {
            case "INSPECT" -> {
                StdInspection r = inspectionMapper.selectById(itemId);
                yield r == null ? "" : r.getDocNo();
            }
            case "PATROL" -> {
                StdPatrol r = patrolMapper.selectById(itemId);
                yield r == null ? "" : r.getDocNo();
            }
            case "LUBE" -> {
                StdLube r = lubeMapper.selectById(itemId);
                yield r == null ? "" : r.getDocNo();
            }
            case "PM" -> {
                StdPm r = pmMapper.selectById(itemId);
                yield r == null ? "" : r.getDocNo();
            }
            default -> "";
        };
    }

    @Audit(bizType = "STD", action = "SUBMIT")
    @Transactional(rollbackFor = Exception.class)
    public StdDoc submit(Long id) {
        StdDoc doc = get(id);
        ensureEditable(doc);
        List<?> rows = rows(doc.getDocType(), doc.getDocNo(), doc.getCurrentVersion());
        if (rows.isEmpty()) {
            throw new ValidationException(List.of(com.fmeca.framework.validation.Violation.block(
                    "StdItemsRequired", "items", "标准正文至少 1 条")));
        }
        rows.forEach(row -> validate(row, ValidatorGroup.SUBMIT));
        AuditContext.snapshotBefore(doc);
        AuditContext.bizNo(doc.getDocNo());
        doc.setStatus(StdStateMachine.next(StdDocStatus.valueOf(doc.getStatus()), StdDocEvent.SUBMIT).name());
        docMapper.updateById(doc);
        return doc;
    }

    @Audit(bizType = "STD", action = "REJECT")
    @Transactional(rollbackFor = Exception.class)
    public StdDoc reject(Long id, String reason) {
        StdDoc doc = get(id);
        if (!StdDocStatus.PENDING.name().equals(doc.getStatus())) {
            throw new BizException("STD_NOT_PENDING", "仅待评审标准可退回");
        }
        if (reason == null || reason.isBlank()) throw new BizException("REJECT_REASON_REQUIRED", "退回理由必填");
        AuditContext.snapshotBefore(doc);
        AuditContext.bizNo(doc.getDocNo());
        doc.setStatus(StdStateMachine.next(StdDocStatus.PENDING, StdDocEvent.REJECT).name());
        doc.setRemark("退回：" + reason);
        docMapper.updateById(doc);
        return doc;
    }

    private void ensureEditable(StdDoc doc) {
        if (!StdDocStatus.DRAFT.name().equals(doc.getStatus())
                && !StdDocStatus.RETURNED.name().equals(doc.getStatus())) {
            throw new BizException("STD_NOT_EDITABLE", "仅草稿/退回状态可编辑：" + doc.getStatus());
        }
    }

    private void validate(Object body, ValidatorGroup group) {
        ValidationResult result = validatorRegistry.validate(group, body, null);
        if (result.blocked()) throw new ValidationException(result.violations());
    }

    private int nextInspectionSeq(String docNo, String version) {
        return inspectionMapper.selectList(itemQuery(docNo, version)).stream()
                .map(StdInspection::getSeqNo).filter(java.util.Objects::nonNull)
                .max(Integer::compareTo).orElse(0) + 1;
    }

    private int nextPatrolSeq(String docNo, String version) {
        return patrolMapper.selectList(itemQuery(docNo, version)).stream()
                .map(StdPatrol::getSeqNo).filter(java.util.Objects::nonNull)
                .max(Integer::compareTo).orElse(0) + 1;
    }

    private int nextLubeSeq(String docNo, String version) {
        return lubeMapper.selectList(itemQuery(docNo, version)).stream()
                .map(StdLube::getSeqNo).filter(java.util.Objects::nonNull)
                .max(Integer::compareTo).orElse(0) + 1;
    }

    private int nextPmSeq(String docNo, String version) {
        return pmMapper.selectList(itemQuery(docNo, version)).stream()
                .map(StdPm::getSeqNo).filter(java.util.Objects::nonNull)
                .max(Integer::compareTo).orElse(0) + 1;
    }

    private void renumberInspections(String docNo, String version) {
        int seq = 1;
        for (StdInspection row : inspectionMapper.selectList(itemQuery(docNo, version))) {
            if (!Integer.valueOf(seq).equals(row.getSeqNo())) {
                row.setSeqNo(seq);
                inspectionMapper.updateById(row);
            }
            seq++;
        }
    }

    private void renumberPatrols(String docNo, String version) {
        int seq = 1;
        for (StdPatrol row : patrolMapper.selectList(itemQuery(docNo, version))) {
            if (!Integer.valueOf(seq).equals(row.getSeqNo())) {
                row.setSeqNo(seq);
                patrolMapper.updateById(row);
            }
            seq++;
        }
    }

    private void renumberLubes(String docNo, String version) {
        int seq = 1;
        for (StdLube row : lubeMapper.selectList(itemQuery(docNo, version))) {
            if (!Integer.valueOf(seq).equals(row.getSeqNo())) {
                row.setSeqNo(seq);
                lubeMapper.updateById(row);
            }
            seq++;
        }
    }

    private void renumberPms(String docNo, String version) {
        int seq = 1;
        for (StdPm row : pmMapper.selectList(itemQuery(docNo, version))) {
            if (!Integer.valueOf(seq).equals(row.getSeqNo())) {
                row.setSeqNo(seq);
                pmMapper.updateById(row);
            }
            seq++;
        }
    }

    /** BR-6.1.6：润滑完整性，应用层计算，禁止手填 */
    public String computeLubeCompleteness(StdLube l) {
        String attr = l.getLubeAttr();
        if (attr == null) return "PARTIAL";
        return switch (attr) {
            case "TBC" -> "TBC";
            case "NO_OIL", "MAINT_FREE" -> (has(l.getLubePoint()) && has(l.getSourceDoc()) && l.getApproveDate() != null)
                    ? "COMPLETE" : "PARTIAL";
            default -> {
                boolean ok = has(l.getLubeMethod()) && has(l.getLubePoint()) && has(l.getOilType())
                        && has(l.getOilBrand()) && has(l.getOilSpec()) && l.getFirstFill() != null
                        && has(l.getRefillCycle()) && l.getRefillQty() != null && has(l.getRefillMethod())
                        && has(l.getOilLevelStd()) && has(l.getChangeCycle()) && l.getChangeQty() != null
                        && has(l.getChangeMethod()) && l.getOwnerId() != null;
                yield ok ? "COMPLETE" : "PARTIAL";
            }
        };
    }

    private boolean has(String s) { return s != null && !s.isBlank(); }
}
