package com.fmeca.biz.release.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fmeca.biz.release.entity.*;
import com.fmeca.biz.release.mapper.*;
import com.fmeca.biz.release.support.BatchEvent;
import com.fmeca.biz.release.support.BatchStateMachine;
import com.fmeca.biz.release.support.BatchStatus;
import com.fmeca.biz.standard.entity.StdDoc;
import com.fmeca.biz.standard.mapper.StdDocMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import com.fmeca.framework.sys.facade.UserFacade;
import com.fmeca.framework.validation.ValidationException;
import com.fmeca.framework.validation.Violation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 发布批次（M4-04）：15 项检查、7 位会签、问题台账、12 项统计与发布门禁。
 */
@Service
@RequiredArgsConstructor
public class ReleaseBatchService {

    private static final List<String> DISCIPLINES =
            List.of("EQUIP", "MAINTAIN", "PRODUCTION", "PROCESS", "QUALITY", "SAFETY", "FINAL");
    private static final Set<String> CHECK_RESULTS = Set.of("TBC", "PASS", "FAIL", "NA");
    private static final Set<String> APPROVAL_RESULTS = Set.of("TBC", "PASS", "PASS_COND", "REJECT", "NA");
    private static final Set<String> ISSUE_STATUSES = Set.of("OPEN", "FIXING", "CLOSED", "RISK_ACCEPTED");

    private final WfReleaseBatchMapper batchMapper;
    private final WfReleaseDocMapper releaseDocMapper;
    private final WfCheckItemMapper checkMapper;
    private final WfApprovalMapper approvalMapper;
    private final WfIssueMapper issueMapper;
    private final SysCheckTplMapper checkTplMapper;
    private final StdDocMapper stdDocMapper;
    private final NoGenerator noGenerator;
    private final ObjectMapper objectMapper;
    private final UserFacade userFacade;
    private final ReleaseGateService gateService;
    private final ReleasePublisher publisher;

    /** 15 项闭环检查模板（M5-04 补查询接口，供发布包导出与前端展示） */
    public List<SysCheckTpl> checkTemplates() {
        return checkTplMapper.selectList(new LambdaQueryWrapper<SysCheckTpl>()
                .orderByAsc(SysCheckTpl::getItemNo));
    }

    public List<WfReleaseBatch> list(String status) {
        LambdaQueryWrapper<WfReleaseBatch> qw = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) qw.eq(WfReleaseBatch::getStatus, status.trim().toUpperCase());
        qw.orderByDesc(WfReleaseBatch::getBatchNo);
        return batchMapper.selectList(qw);
    }

    public WfReleaseBatch get(Long id) {
        WfReleaseBatch b = batchMapper.selectById(id);
        if (b == null) throw new BizException("BATCH_NOT_FOUND", "发布批次不存在：" + id);
        return b;
    }

    @Audit(bizType = "BATCH", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public WfReleaseBatch create(String batchName, String scopeJson) {
        WfReleaseBatch batch = new WfReleaseBatch();
        batch.setBatchNo(noGenerator.next(SeqKey.BATCH, null));
        batch.setBatchName(batchName == null || batchName.isBlank() ? "维护标准发布批次" : batchName);
        batch.setScopeJson(scopeJson == null || scopeJson.isBlank() ? "{}" : scopeJson);
        batch.setStatus(BatchStatus.DRAFT.name());
        batch.setConclusion("PENDING");
        batch.setRev(0); batch.setDeleted(0);
        batchMapper.insert(batch);
        AuditContext.bizNo(batch.getBatchNo());

        for (SysCheckTpl tpl : checkTplMapper.selectList(new LambdaQueryWrapper<SysCheckTpl>()
                .orderByAsc(SysCheckTpl::getItemNo))) {
            WfCheckItem item = new WfCheckItem();
            item.setBatchId(batch.getId());
            item.setItemNo(tpl.getItemNo());
            item.setItemName(tpl.getItemName());
            item.setJudgeStd(tpl.getJudgeStd());
            item.setResult("TBC");
            item.setRev(0); item.setDeleted(0);
            checkMapper.insert(item);
        }
        int seq = 1;
        for (String discipline : DISCIPLINES) {
            WfApproval approval = new WfApproval();
            approval.setBatchId(batch.getId());
            approval.setSeqNo(seq++);
            approval.setDiscipline(discipline);
            approval.setResult("TBC");
            approval.setRev(0); approval.setDeleted(0);
            approvalMapper.insert(approval);
        }
        return batch;
    }

    public List<WfReleaseDoc> docs(Long batchId) {
        return releaseDocMapper.selectList(new LambdaQueryWrapper<WfReleaseDoc>()
                .eq(WfReleaseDoc::getBatchId, batchId).orderByAsc(WfReleaseDoc::getDocNo));
    }

    public List<WfCheckItem> checks(Long batchId) {
        return checkMapper.selectList(new LambdaQueryWrapper<WfCheckItem>()
                .eq(WfCheckItem::getBatchId, batchId).orderByAsc(WfCheckItem::getItemNo));
    }

    public List<WfApproval> approvals(Long batchId) {
        return approvalMapper.selectList(new LambdaQueryWrapper<WfApproval>()
                .eq(WfApproval::getBatchId, batchId).orderByAsc(WfApproval::getSeqNo));
    }

    public List<WfIssue> issues(Long batchId) {
        LambdaQueryWrapper<WfIssue> qw = new LambdaQueryWrapper<>();
        if (batchId != null) qw.eq(WfIssue::getBatchId, batchId);
        qw.orderByDesc(WfIssue::getIssueNo);
        return issueMapper.selectList(qw);
    }

    /** 纳入 PENDING 标准文档 */
    @Audit(bizType = "BATCH", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public WfReleaseDoc includeDoc(Long batchId, String docNo) {
        WfReleaseBatch batch = get(batchId);
        if (!BatchStatus.DRAFT.name().equals(batch.getStatus())) {
            throw new BizException("BATCH_NOT_EDITABLE", "仅草稿批次可增删文档");
        }
        StdDoc doc = stdDocMapper.selectOne(new LambdaQueryWrapper<StdDoc>().eq(StdDoc::getDocNo, docNo));
        if (doc == null) throw new BizException("STD_NOT_FOUND", "标准文档不存在：" + docNo);
        if (!"PENDING".equals(doc.getStatus())) {
            throw new BizException("STD_NOT_PENDING", "仅待评审标准可纳入批次：" + docNo);
        }
        WfReleaseDoc link = new WfReleaseDoc();
        link.setBatchId(batchId);
        link.setDocNo(doc.getDocNo());
        link.setDocType(doc.getDocType());
        link.setVersion(doc.getCurrentVersion());
        link.setRev(0); link.setDeleted(0);
        releaseDocMapper.insert(link);
        AuditContext.bizNo(batch.getBatchNo());
        return link;
    }

    @Audit(bizType = "BATCH", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public void removeDoc(Long batchId, String docNo) {
        WfReleaseBatch batch = get(batchId);
        if (!BatchStatus.DRAFT.name().equals(batch.getStatus())) {
            throw new BizException("BATCH_NOT_EDITABLE", "仅草稿批次可增删文档");
        }
        releaseDocMapper.delete(new LambdaQueryWrapper<WfReleaseDoc>()
                .eq(WfReleaseDoc::getBatchId, batchId).eq(WfReleaseDoc::getDocNo, docNo));
    }

    @Audit(bizType = "BATCH", action = "SUBMIT")
    @Transactional(rollbackFor = Exception.class)
    public WfReleaseBatch toSigning(Long batchId) {
        WfReleaseBatch batch = get(batchId);
        if (docs(batchId).isEmpty()) throw new BizException("BATCH_EMPTY", "批次至少纳入 1 份标准文档");
        for (WfReleaseDoc d : docs(batchId)) {
            StdDoc doc = stdDocMapper.selectOne(new LambdaQueryWrapper<StdDoc>().eq(StdDoc::getDocNo, d.getDocNo()));
            if (doc == null || !"PENDING".equals(doc.getStatus())) {
                throw new BizException("STD_NOT_PENDING", "存在非待评审标准：" + d.getDocNo());
            }
        }
        AuditContext.snapshotBefore(batch);
        AuditContext.bizNo(batch.getBatchNo());
        batch.setStatus(BatchStateMachine.next(BatchStatus.valueOf(batch.getStatus()), BatchEvent.TO_SIGN).name());
        batchMapper.updateById(batch);
        return batch;
    }

    @Audit(bizType = "BATCH", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public WfCheckItem saveCheck(Long batchId, Long checkId, String result, String evidence,
                                 Long ownerId, LocalDate checkedDate) {
        get(batchId);
        if (!CHECK_RESULTS.contains(result)) throw new BizException("CHECK_RESULT_INVALID", "检查结果非法：" + result);
        WfCheckItem item = checkMapper.selectById(checkId);
        if (item == null || !batchId.equals(item.getBatchId())) {
            throw new BizException("CHECK_NOT_FOUND", "检查项不存在：" + checkId);
        }
        AuditContext.snapshotBefore(item);
        item.setResult(result);
        item.setEvidence(evidence);
        item.setOwnerId(ownerId);
        item.setCheckedDate(checkedDate == null ? LocalDate.now() : checkedDate);
        checkMapper.updateById(item);
        return item;
    }

    @Audit(bizType = "BATCH", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public WfApproval saveApproval(Long batchId, String discipline, Long approverId,
                                   String opinion, String result) {
        WfReleaseBatch batch = get(batchId);
        if (!DISCIPLINES.contains(discipline)) throw new BizException("DISCIPLINE_INVALID", "未知专业会签位：" + discipline);
        if (!APPROVAL_RESULTS.contains(result)) throw new BizException("APPROVAL_RESULT_INVALID", "会签结论非法：" + result);
        WfApproval approval = approvalMapper.selectOne(new LambdaQueryWrapper<WfApproval>()
                .eq(WfApproval::getBatchId, batchId).eq(WfApproval::getDiscipline, discipline));
        if (approval == null) throw new BizException("APPROVAL_NOT_FOUND", "会签位不存在：" + discipline);
        if ("PASS_COND".equals(result) && (opinion == null || opinion.isBlank())) {
            throw new BizException("COND_OPINION_REQUIRED", "有条件通过必须写明条件并闭环");
        }
        if ("NA".equals(result) && (opinion == null || opinion.isBlank())) {
            throw new BizException("NA_REASON_REQUIRED", "不适用(NA)必须注明原因");
        }
        AuditContext.snapshotBefore(approval);
        AuditContext.bizNo(batch.getBatchNo());
        approval.setApproverId(approverId);
        approval.setOpinion(opinion);
        approval.setResult(result);
        approval.setDecidedAt(LocalDateTime.now());
        approvalMapper.updateById(approval);
        return approval;
    }

    @Audit(bizType = "BATCH", action = "SUBMIT")
    @Transactional(rollbackFor = Exception.class)
    public WfReleaseBatch toApproving(Long batchId) {
        WfReleaseBatch batch = get(batchId);
        if (!BatchStatus.SIGNING.name().equals(batch.getStatus())) {
            throw new BizException("BATCH_STATUS_INVALID", "仅会签中批次可进入审批：" + batch.getStatus());
        }
        long pending = checkMapper.selectCount(new LambdaQueryWrapper<WfCheckItem>()
                .eq(WfCheckItem::getBatchId, batchId)
                .and(w -> w.eq(WfCheckItem::getResult, "TBC").or().eq(WfCheckItem::getResult, "FAIL")));
        if (pending > 0) throw new BizException("CHECK_NOT_PASSED", "存在待检查/不通过项：" + pending);
        if (issueMapper.selectCount(new LambdaQueryWrapper<WfIssue>()
                .in(WfIssue::getStatus, List.of("OPEN", "FIXING"))) > 0) {
            throw new BizException("ISSUE_OPEN", "存在未关闭问题");
        }
        AuditContext.snapshotBefore(batch);
        AuditContext.bizNo(batch.getBatchNo());
        batch.setStatus(BatchStateMachine.next(BatchStatus.SIGNING, BatchEvent.TO_APPROVE).name());
        batchMapper.updateById(batch);
        return batch;
    }

    @Audit(bizType = "ISSUE", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public WfIssue createIssue(Long batchId, String issueDesc, String impact, Long ownerId) {
        WfIssue issue = new WfIssue();
        issue.setIssueNo(noGenerator.next(SeqKey.ISSUE, null));
        issue.setBatchId(batchId);
        issue.setIssueDesc(issueDesc);
        issue.setImpact(impact);
        issue.setOwnerId(ownerId);
        issue.setStatus("OPEN");
        issue.setRev(0); issue.setDeleted(0);
        issueMapper.insert(issue);
        AuditContext.bizNo(issue.getIssueNo());
        return issue;
    }

    @Audit(bizType = "ISSUE", action = "UPDATE")
    @Transactional(rollbackFor = Exception.class)
    public WfIssue updateIssue(Long issueId, String status, String closeEvidence,
                               Long acceptedBy, LocalDate reviewDate) {
        WfIssue issue = issueMapper.selectById(issueId);
        if (issue == null) throw new BizException("ISSUE_NOT_FOUND", "问题不存在：" + issueId);
        if (!ISSUE_STATUSES.contains(status)) throw new BizException("ISSUE_STATUS_INVALID", "问题状态非法：" + status);
        if ("RISK_ACCEPTED".equals(status) && (acceptedBy == null || reviewDate == null)) {
            throw new BizException("RISK_ACCEPT_REQUIRED", "接受风险必须填写批准人与复审日期");
        }
        AuditContext.snapshotBefore(issue);
        AuditContext.bizNo(issue.getIssueNo());
        issue.setStatus(status);
        issue.setCloseEvidence(closeEvidence);
        issue.setAcceptedBy(acceptedBy);
        issue.setReviewDate(reviewDate);
        if ("CLOSED".equals(status)) issue.setCloseDate(LocalDate.now());
        issueMapper.updateById(issue);
        return issue;
    }

    public List<Violation> gate(Long batchId) {
        return gateService.check(get(batchId));
    }

    public Map<String, Object> stats() {
        return gateService.stats();
    }

    /** 门禁全绿后批准发布：冻结快照 + 切换版本（M4-05） */
    @Audit(bizType = "BATCH", action = "APPROVE")
    @Transactional(rollbackFor = Exception.class)
    public WfReleaseBatch approve(Long batchId, String controlledLocation) {
        WfReleaseBatch batch = get(batchId);
        if (!BatchStatus.APPROVING.name().equals(batch.getStatus())) {
            throw new BizException("BATCH_STATUS_INVALID", "仅审批中批次可发布：" + batch.getStatus());
        }
        List<Violation> violations = gateService.check(batch);
        if (!violations.isEmpty()) throw new ValidationException(violations);
        WfApproval finalApproval = approvalMapper.selectOne(new LambdaQueryWrapper<WfApproval>()
                .eq(WfApproval::getBatchId, batchId).eq(WfApproval::getDiscipline, "FINAL"));
        Long approverId = finalApproval == null ? userFacade.currentUserId() : finalApproval.getApproverId();
        AuditContext.snapshotBefore(batch);
        AuditContext.bizNo(batch.getBatchNo());
        batch.setStatus(BatchStateMachine.next(BatchStatus.APPROVING, BatchEvent.APPROVE).name());
        batch.setConclusion("RELEASED");
        batch.setFinalApproverId(approverId);
        batch.setApproveDate(LocalDate.now());
        batch.setControlledLocation(controlledLocation);
        batch.setStatsJson(writeJson(gateService.stats()));
        batchMapper.updateById(batch);

        publisher.publish(batchId, approverId);
        return batch;
    }

    @Audit(bizType = "BATCH", action = "REJECT")
    @Transactional(rollbackFor = Exception.class)
    public WfReleaseBatch reject(Long batchId, String reason) {
        WfReleaseBatch batch = get(batchId);
        if (!BatchStateMachine.canTransition(BatchStatus.valueOf(batch.getStatus()), BatchEvent.REJECT)) {
            throw new BizException("BATCH_STATUS_INVALID", "当前批次状态不可退回：" + batch.getStatus());
        }
        if (reason == null || reason.isBlank()) throw new BizException("REJECT_REASON_REQUIRED", "退回理由必填");
        AuditContext.snapshotBefore(batch);
        AuditContext.bizNo(batch.getBatchNo());
        batch.setStatus(BatchStateMachine.next(BatchStatus.valueOf(batch.getStatus()), BatchEvent.REJECT).name());
        batch.setConclusion("RETURNED");
        batch.setConclusionNote(reason);
        batchMapper.updateById(batch);
        return batch;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BizException("JSON_SERIALIZE_FAILED", "统计快照序列化失败");
        }
    }
}
