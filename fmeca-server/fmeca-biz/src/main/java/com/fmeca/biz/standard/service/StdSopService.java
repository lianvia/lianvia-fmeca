package com.fmeca.biz.standard.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.standard.entity.StdDoc;
import com.fmeca.biz.standard.entity.StdPm;
import com.fmeca.biz.standard.entity.StdSop;
import com.fmeca.biz.standard.entity.StdSopStep;
import com.fmeca.biz.standard.mapper.StdDocMapper;
import com.fmeca.biz.standard.mapper.StdPmMapper;
import com.fmeca.biz.standard.mapper.StdSopMapper;
import com.fmeca.biz.standard.mapper.StdSopStepMapper;
import com.fmeca.biz.standard.support.StdDocEvent;
import com.fmeca.biz.standard.support.StdDocStatus;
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
import com.fmeca.framework.validation.Violation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * SOP 与步骤（M4-03）：从保养任务派生草稿、步骤连续编排、提交门禁。
 * SOP 的最终批准/发布由 M4-04 发布批次统一驱动，此处只到 PENDING。
 */
@Service
@RequiredArgsConstructor
public class StdSopService {

    private final StdSopMapper sopMapper;
    private final StdSopStepMapper stepMapper;
    private final StdDocMapper docMapper;
    private final StdPmMapper pmMapper;
    private final NoGenerator noGenerator;
    private final ValidatorRegistry validatorRegistry;

    public List<StdSop> list(Long equipmentId, String status) {
        LambdaQueryWrapper<StdSop> qw = new LambdaQueryWrapper<>();
        if (equipmentId != null) qw.eq(StdSop::getEquipmentId, equipmentId);
        if (status != null && !status.isBlank()) qw.eq(StdSop::getStatus, status.trim().toUpperCase());
        qw.orderByAsc(StdSop::getDocNo);
        return sopMapper.selectList(qw);
    }

    public StdSop get(Long id) {
        StdSop sop = sopMapper.selectById(id);
        if (sop == null) throw new BizException("SOP_NOT_FOUND", "SOP 不存在：" + id);
        return sop;
    }

    public List<StdSopStep> steps(Long sopId) {
        return stepMapper.selectList(new LambdaQueryWrapper<StdSopStep>()
                .eq(StdSopStep::getSopId, sopId).orderByAsc(StdSopStep::getStepNo));
    }

    @Audit(bizType = "SOP", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public StdSop createFromPm(Long pmId) {
        StdPm pm = pmMapper.selectById(pmId);
        if (pm == null) throw new BizException("PM_NOT_FOUND", "保养任务不存在：" + pmId);
        if (pm.getSopDocNo() != null && !pm.getSopDocNo().isBlank()) {
            throw new BizException("SOP_ALREADY_EXISTS", "该保养任务已关联 SOP：" + pm.getSopDocNo());
        }
        if ("PUBLISHED".equals(pm.getStatus())) {
            throw new BizException("PM_PUBLISHED", "已发布保养标准需先修订，再为修订版生成 SOP");
        }
        StdSop sop = new StdSop();
        sop.setDocNo(noGenerator.next(SeqKey.SOP, null));
        sop.setVersion("1.0");
        sop.setPmDocNo(pm.getDocNo());
        sop.setEquipmentId(pm.getEquipmentId());
        sop.setSopTitle(pm.getTaskName());
        sop.setStatus(StdDocStatus.DRAFT.name());
        sop.setIsCurrent(1); sop.setRev(0); sop.setDeleted(0);
        sopMapper.insert(sop);
        AuditContext.bizNo(sop.getDocNo());

        StdDoc doc = new StdDoc();
        doc.setDocNo(sop.getDocNo()); doc.setDocType("SOP");
        doc.setEquipmentId(sop.getEquipmentId()); doc.setComponentId(pm.getComponentId());
        doc.setTitle(sop.getSopTitle()); doc.setCurrentVersion("1.0");
        doc.setStatus(StdDocStatus.DRAFT.name()); doc.setOwnerPostId(pm.getPostId());
        doc.setRev(0); doc.setDeleted(0);
        docMapper.insert(doc);

        pm.setNeedSop("Y");
        pm.setSopDocNo(sop.getDocNo());
        pmMapper.updateById(pm);
        return sop;
    }

    @Audit(bizType = "SOP", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public StdSopStep addStep(Long sopId, StdSopStep body, Integer atStepNo) {
        StdSop sop = get(sopId);
        ensureEditable(sop);
        List<StdSopStep> existing = steps(sopId);
        int target = atStepNo == null ? existing.size() + 1 : Math.max(1, Math.min(atStepNo, existing.size() + 1));
        // 先腾出位置：目标及之后步骤号 +1
        for (int i = existing.size() - 1; i >= target - 1; i--) {
            StdSopStep row = existing.get(i);
            row.setStepNo(row.getStepNo() + 1);
            stepMapper.updateById(row);
        }
        body.setId(null);
        body.setSopId(sopId);
        body.setDocNo(sop.getDocNo());
        body.setVersion(sop.getVersion());
        body.setStepNo(target);
        body.setDeleted(0); body.setRev(0);
        if (body.getPreparation() == null) body.setPreparation("");
        if (body.getTools() == null) body.setTools("");
        if (body.getProcessParam() == null) body.setProcessParam("");
        if (body.getRefDrawing() == null) body.setRefDrawing("");
        validate(body);
        AuditContext.bizNo(sop.getDocNo());
        stepMapper.insert(body);
        return body;
    }

    @Audit(bizType = "SOP", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public StdSopStep updateStep(Long sopId, Integer stepNo, StdSopStep body) {
        StdSop sop = get(sopId);
        ensureEditable(sop);
        StdSopStep old = stepByNo(sopId, stepNo);
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(sop.getDocNo());
        old.setPreparation(body.getPreparation());
        old.setActivity(body.getActivity());
        old.setKeyPoint(body.getKeyPoint());
        old.setProcessParam(body.getProcessParam());
        old.setTools(body.getTools());
        old.setQualityCheck(body.getQualityCheck());
        old.setAcceptStd(body.getAcceptStd());
        old.setDisposal(body.getDisposal());
        old.setSafetyNote(body.getSafetyNote());
        old.setRecordReq(body.getRecordReq());
        old.setPostId(body.getPostId());
        old.setRefDrawing(body.getRefDrawing());
        validate(old);
        stepMapper.updateById(old);
        return old;
    }

    @Audit(bizType = "SOP", action = "DELETE")
    @Transactional(rollbackFor = Exception.class)
    public void deleteStep(Long sopId, Integer stepNo) {
        StdSop sop = get(sopId);
        ensureEditable(sop);
        StdSopStep old = stepByNo(sopId, stepNo);
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(sop.getDocNo());
        stepMapper.deleteById(old.getId());
        renumber(sopId);
    }

    @Audit(bizType = "SOP", action = "SUBMIT")
    @Transactional(rollbackFor = Exception.class)
    public StdSop submit(Long sopId) {
        StdSop sop = get(sopId);
        ensureEditable(sop);
        List<StdSopStep> rows = steps(sopId);
        if (rows.isEmpty()) {
            throw new ValidationException(List.of(Violation.block("SopStepRequired", "steps", "SOP 至少 1 步")));
        }
        rows.forEach(this::validate);
        AuditContext.snapshotBefore(sop);
        AuditContext.bizNo(sop.getDocNo());
        sop.setStatus(StdStateMachine.next(StdDocStatus.valueOf(sop.getStatus()), StdDocEvent.SUBMIT).name());
        sopMapper.updateById(sop);
        StdDoc doc = docMapper.selectOne(new LambdaQueryWrapper<StdDoc>().eq(StdDoc::getDocNo, sop.getDocNo()));
        if (doc != null) {
            doc.setStatus(sop.getStatus());
            docMapper.updateById(doc);
        }
        return sop;
    }

    /** 一键完成（M7）：DRAFT/RETURNED → PUBLISHED，跳过 PENDING；步骤校验照常 */
    @Audit(bizType = "SOP", action = "FINISH")
    @Transactional(rollbackFor = Exception.class)
    public StdSop finish(Long sopId) {
        StdSop sop = get(sopId);
        List<StdSopStep> rows = steps(sopId);
        if (rows.isEmpty()) {
            throw new ValidationException(List.of(Violation.block("SopStepRequired", "steps", "SOP 至少 1 步")));
        }
        rows.forEach(this::validate);
        AuditContext.snapshotBefore(sop);
        AuditContext.bizNo(sop.getDocNo());
        sop.setStatus(StdStateMachine.next(
                StdDocStatus.valueOf(sop.getStatus()), StdDocEvent.FINISH).name());
        sopMapper.updateById(sop);
        StdDoc doc = docMapper.selectOne(new LambdaQueryWrapper<StdDoc>().eq(StdDoc::getDocNo, sop.getDocNo()));
        if (doc != null) {
            doc.setStatus(sop.getStatus());
            docMapper.updateById(doc);
        }
        return sop;
    }

    @Audit(bizType = "SOP", action = "REJECT")
    @Transactional(rollbackFor = Exception.class)
    public StdSop reject(Long sopId, String reason) {
        StdSop sop = get(sopId);
        if (!StdDocStatus.PENDING.name().equals(sop.getStatus())) {
            throw new BizException("SOP_NOT_PENDING", "仅待评审 SOP 可退回");
        }
        if (reason == null || reason.isBlank()) throw new BizException("REJECT_REASON_REQUIRED", "退回理由必填");
        AuditContext.snapshotBefore(sop);
        AuditContext.bizNo(sop.getDocNo());
        sop.setStatus(StdStateMachine.next(StdDocStatus.PENDING, StdDocEvent.REJECT).name());
        sopMapper.updateById(sop);
        StdDoc doc = docMapper.selectOne(new LambdaQueryWrapper<StdDoc>().eq(StdDoc::getDocNo, sop.getDocNo()));
        if (doc != null) {
            doc.setStatus(sop.getStatus());
            docMapper.updateById(doc);
        }
        return sop;
    }

    private StdSopStep stepByNo(Long sopId, Integer stepNo) {
        StdSopStep step = stepMapper.selectOne(new LambdaQueryWrapper<StdSopStep>()
                .eq(StdSopStep::getSopId, sopId).eq(StdSopStep::getStepNo, stepNo));
        if (step == null) throw new BizException("SOP_STEP_NOT_FOUND", "步骤不存在：" + stepNo);
        return step;
    }

    private void renumber(Long sopId) {
        int seq = 1;
        for (StdSopStep row : steps(sopId)) {
            if (!Integer.valueOf(seq).equals(row.getStepNo())) {
                row.setStepNo(seq);
                stepMapper.updateById(row);
            }
            seq++;
        }
    }

    private void ensureEditable(StdSop sop) {
        if (!StdDocStatus.DRAFT.name().equals(sop.getStatus())
                && !StdDocStatus.RETURNED.name().equals(sop.getStatus())) {
            throw new BizException("SOP_NOT_EDITABLE", "仅草稿/退回状态可编辑：" + sop.getStatus());
        }
    }

    private void validate(StdSopStep step) {
        ValidationResult result = validatorRegistry.validate(ValidatorGroup.SAVE, step, null);
        if (result.blocked()) throw new ValidationException(result.violations());
    }
}
