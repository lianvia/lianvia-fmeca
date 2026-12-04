package com.fmeca.biz.analysis.rcm.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.mapper.FmRecordMapper;
import com.fmeca.biz.analysis.fm.service.FmRecordService;
import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.biz.analysis.rcm.entity.RcmTraceView;
import com.fmeca.biz.analysis.rcm.mapper.RcmDecisionMapper;
import com.fmeca.biz.analysis.rcm.mapper.RcmStrategyMapper;
import com.fmeca.biz.support.doc.DocEvent;
import com.fmeca.biz.support.doc.DocStateMachine;
import com.fmeca.biz.support.doc.DocStatus;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import com.fmeca.framework.sys.facade.UserFacade;
import com.fmeca.framework.validation.ValidationException;
import com.fmeca.framework.validation.ValidationResult;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.ValidatorRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/**
 * RCM 决策服务（M3-03/04）。
 *
 * <ul>
 *   <li>一条 FMEA 失效模式对应一条 RCM（uk_rcm_fm，重复由 DB 唯一键兜底，服务层先查重给友好提示）；</li>
 *   <li>编号 RCM-{n} 厂内全局（SeqKey.RCM，GLOBAL）；</li>
 *   <li>转 RCM 自动带出功能/标准与失效模式快照、设备/部件/FMEA 编号，无需手工抄写；</li>
 *   <li>7 步向导分步保存（saveStep）、提交复核（validatorRegistry 统一校验）、状态流转复用 DocStateMachine；</li>
 *   <li>反查 trace 返回来源 FMEA 摘要与下游策略/任务计数。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class RcmDecisionService {

    private final RcmDecisionMapper rcmMapper;
    private final RcmStrategyMapper strategyMapper;
    private final FmRecordService fmRecordService;
    private final FmRecordMapper fmRecordMapper;
    private final NoGenerator noGenerator;
    private final ValidatorRegistry validatorRegistry;
    private final UserFacade userFacade;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    /** 按设备/状态查询列表 */
    public List<RcmDecision> list(Long equipmentId, String status) {
        LambdaQueryWrapper<RcmDecision> qw = new LambdaQueryWrapper<>();
        if (equipmentId != null) {
            qw.eq(RcmDecision::getEquipmentId, equipmentId);
        }
        if (status != null && !status.isBlank()) {
            qw.eq(RcmDecision::getStatus, status.trim().toUpperCase());
        }
        qw.orderByAsc(RcmDecision::getRcmNo);
        return rcmMapper.selectList(qw);
    }

    public RcmDecision get(Long id) {
        RcmDecision rcm = rcmMapper.selectById(id);
        if (rcm == null) {
            throw new BizException("RCM_NOT_FOUND", "RCM 决策不存在：" + id);
        }
        return rcm;
    }

    /**
     * 从 FMEA 行转 RCM：带出功能/标准快照、失效模式快照、设备/部件/FMEA 编号。
     * 决策字段以 TBC / TO_REVIEW 作"待决策"占位，由 7 步向导逐步替换；
     * 未走完向导直接提交会被 {@code RcmWizardComplete} 拦截。
     */
    @Audit(bizType = "RCM", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public RcmDecision createFromFm(Long fmId, RcmDecision input) {
        FmRecord fm = fmRecordService.get(fmId);
        LambdaQueryWrapper<RcmDecision> dup = new LambdaQueryWrapper<RcmDecision>()
                .eq(RcmDecision::getFmId, fmId);
        if (rcmMapper.selectCount(dup) > 0) {
            throw new BizException("RCM_ALREADY_EXISTS", "该 FMEA 已存在 RCM 决策，请勿重复转换");
        }
        RcmDecision rcm = input == null ? new RcmDecision() : input;
        rcm.setId(null);
        rcm.setRcmNo(noGenerator.next(SeqKey.RCM, null));
        rcm.setFmId(fm.getId());
        rcm.setFmNo(fm.getFmNo());
        rcm.setEquipmentId(fm.getEquipmentId());
        rcm.setComponentId(fm.getComponentId());
        rcm.setFuncStdSnapshot(join(fm.getFunctionDesc(), fm.getPerfStd()));
        rcm.setFailureModeSnapshot(join(fm.getFailureMode(), fm.getFailureCause()));
        // 7 步向导占位：待确认 / 待评审
        rcm.setConsequenceType("TBC");
        rcm.setSafetyEnvConsequence("TBC");
        rcm.setHiddenFunction("TBC");
        rcm.setDetectableSign("TBC");
        rcm.setPfInterval("");
        rcm.setPfBasis("");
        rcm.setStateTaskApplicable("TBC");
        rcm.setRestoreTaskApplicable("TBC");
        rcm.setReplaceTaskApplicable("TBC");
        rcm.setFinalStrategy("TO_REVIEW");
        rcm.setStrategyBasis("");
        rcm.setInitCycle("");
        rcm.setCycleBasis("");
        rcm.setVerifyMetric("");
        rcm.setHiddenTestReq("");
        rcm.setNoTaskDisposal("");
        rcm.setStateTaskDesc("");
        rcm.setRestoreTaskDesc("");
        rcm.setReplaceTaskDesc("");
        rcm.setStatus("DRAFT");
        rcm.setRev(0);
        rcm.setDeleted(0);
        rcm.setTaskNos(null);
        rcm.setReviewResult(null);
        rcm.setReviewerId(null);
        rcm.setReviewDate(null);
        rcmMapper.insert(rcm);
        AuditContext.bizNo(rcm.getRcmNo());
        return rcmMapper.selectById(rcm.getId());
    }

    /**
     * 7 步向导分步保存：仅 DRAFT/RETURNED 可编辑（已批准不可直接改，D1 纪律）。
     * step 1~7 对应 FR-4.2：后果类别 → 安全/环境后果 → 隐蔽功能 → 劣化征兆 →
     * P-F 间隔 → 三态适用性 → 最终策略。
     */
    @Audit(bizType = "RCM", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public RcmDecision saveStep(Long id, int step, RcmDecision patch) {
        RcmDecision rcm = editable(id);
        if (patch == null) {
            throw new BizException("RCM_STEP_EMPTY", "步骤数据为空");
        }
        applyStep(rcm, step, patch);
        rcmMapper.updateById(rcm);
        AuditContext.bizNo(rcm.getRcmNo());
        return rcmMapper.selectById(id);
    }

    /** 按 fm_id 回查源 FMEA 的 D，构造跨表校验上下文（HiddenFunctionD8） */
    private com.fmeca.biz.analysis.rcm.validator.RcmValidationContext contextFor(RcmDecision rcm) {
        Integer d = null;
        if (rcm.getFmId() != null) {
            FmRecord fm = fmRecordMapper.selectById(rcm.getFmId());
            d = fm == null ? null : fm.getD();
        }
        return new com.fmeca.biz.analysis.rcm.validator.RcmValidationContext(d);
    }

    /** 提交评审：DRAFT/RETURNED → PENDING，触发校验器，@Audit 留痕（收口 M0-07） */
    @Audit(bizType = "RCM", action = "SUBMIT", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public RcmDecision submit(Long id) {
        RcmDecision rcm = get(id);
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(rcm.getStatus()), DocEvent.SUBMIT);
        ValidationResult result = validatorRegistry.validate(
                ValidatorGroup.SUBMIT, rcm, contextFor(rcm));
        if (result.blocked()) {
            throw new ValidationException(result.violations());
        }
        AuditContext.snapshotBefore(rcm);
        AuditContext.bizNo(rcm.getRcmNo());
        rcm.setStatus(target.name());
        rcmMapper.updateById(rcm);
        return rcmMapper.selectById(id);
    }

    /**
     * 一键完成（M7 简易工具）：DRAFT/RETURNED → APPROVED，跳过 PENDING。
     * 复用 7 步完整性与方法纪律校验；允许编制人即完成人。
     */
    @Audit(bizType = "RCM", action = "FINISH", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public RcmDecision finish(Long id) {
        RcmDecision rcm = get(id);
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(rcm.getStatus()), DocEvent.FINISH);
        ValidationResult result = validatorRegistry.validate(
                ValidatorGroup.SUBMIT, rcm, contextFor(rcm));
        if (result.blocked()) {
            throw new ValidationException(result.violations());
        }
        Long currentUserId = userFacade.currentUserId();
        AuditContext.snapshotBefore(rcm);
        AuditContext.bizNo(rcm.getRcmNo());
        rcm.setStatus(target.name());
        rcm.setReviewResult("APPROVED");
        rcm.setReviewerId(currentUserId);
        rcm.setReviewDate(LocalDate.now());
        rcmMapper.updateById(rcm);
        return rcmMapper.selectById(id);
    }

    /** 批准：仅 PENDING；编制人不能批准自己编制的决策 */
    @Audit(bizType = "RCM", action = "APPROVE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public RcmDecision approve(Long id) {
        RcmDecision rcm = get(id);
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(rcm.getStatus()), DocEvent.APPROVE);
        Long currentUserId = userFacade.currentUserId();
        if (currentUserId != null && currentUserId.equals(rcm.getCreatedBy())) {
            throw new BizException("APPROVER_SAME_AS_AUTHOR", "编制人不能批准自己编制的 RCM 决策");
        }
        AuditContext.snapshotBefore(rcm);
        AuditContext.bizNo(rcm.getRcmNo());
        rcm.setStatus(target.name());
        rcm.setReviewResult("APPROVED");
        rcm.setReviewerId(currentUserId);
        rcm.setReviewDate(LocalDate.now());
        rcmMapper.updateById(rcm);
        return rcmMapper.selectById(id);
    }

    /** 退回：仅 PENDING；理由必填并落 review_result */
    @Audit(bizType = "RCM", action = "REJECT", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public RcmDecision reject(Long id, String reason) {
        RcmDecision rcm = get(id);
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(rcm.getStatus()), DocEvent.REJECT);
        if (reason == null || reason.isBlank()) {
            throw new BizException("REJECT_REASON_REQUIRED", "退回必须填写理由");
        }
        AuditContext.snapshotBefore(rcm);
        AuditContext.bizNo(rcm.getRcmNo());
        rcm.setStatus(target.name());
        rcm.setReviewResult(reason.trim());
        rcmMapper.updateById(rcm);
        return rcmMapper.selectById(id);
    }

    /** 反查（FR-4.8）：来源 FMEA 摘要 + 下游策略/任务计数 */
    public RcmTraceView trace(Long id) {
        RcmDecision rcm = get(id);
        FmRecord fm = rcm.getFmId() == null ? null : fmRecordMapper.selectById(rcm.getFmId());
        LambdaQueryWrapper<RcmStrategy> qw = new LambdaQueryWrapper<RcmStrategy>()
                .eq(RcmStrategy::getRcmId, id)
                .orderByAsc(RcmStrategy::getStNo);
        List<RcmStrategy> strategies = strategyMapper.selectList(qw);
        List<String> stNos = strategies.stream().map(RcmStrategy::getStNo).toList();
        long taskCount = rcm.getTaskNos() == null || rcm.getTaskNos().isBlank()
                ? 0L
                : Arrays.stream(rcm.getTaskNos().split(","))
                        .map(String::trim).filter(s -> !s.isEmpty()).count();
        return new RcmTraceView(
                rcm.getId(), rcm.getRcmNo(), rcm.getStatus(),
                rcm.getFmId(), rcm.getFmNo(), fm == null ? null : fm.getStatus(),
                rcm.getFailureModeSnapshot(), rcm.getFuncStdSnapshot(),
                fm == null ? null : fm.getD(),
                stNos.size(), stNos, taskCount);
    }

    /**
     * M3-06 · 内置元件 RCM 决策带出：按模板 JSON 生成一条 DRAFT 决策。
     * JSON 键名与 RcmDecision 字段一致（7 步默认答案）；解析失败抛业务异常；
     * 该 FMEA 已有 RCM 时返回 null（幂等，重复套用/重启安全）。
     * 内置决策是"默认值"不是"结论"，状态一律 DRAFT，现场必须复核。
     */
    @Audit(bizType = "RCM", action = "CREATE_FROM_TPL")
    @Transactional(rollbackFor = Exception.class)
    public RcmDecision createFromTemplate(FmRecord fm, String decisionJson) {
        LambdaQueryWrapper<RcmDecision> dup = new LambdaQueryWrapper<RcmDecision>()
                .eq(RcmDecision::getFmId, fm.getId());
        if (rcmMapper.selectCount(dup) > 0) {
            return null;
        }
        RcmDecision rcm = new RcmDecision();
        rcm.setRcmNo(noGenerator.next(SeqKey.RCM, null));
        rcm.setFmId(fm.getId());
        rcm.setFmNo(fm.getFmNo());
        rcm.setEquipmentId(fm.getEquipmentId());
        rcm.setComponentId(fm.getComponentId());
        rcm.setFuncStdSnapshot(join(fm.getFunctionDesc(), fm.getPerfStd()));
        rcm.setFailureModeSnapshot(join(fm.getFailureMode(), fm.getFailureCause()));
        if (decisionJson != null && !decisionJson.isBlank()) {
            try {
                RcmDecision tpl = objectMapper.readValue(decisionJson, RcmDecision.class);
                rcm.setConsequenceType(nvlOr(tpl.getConsequenceType(), "TBC"));
                rcm.setSafetyEnvConsequence(nvlOr(tpl.getSafetyEnvConsequence(), "TBC"));
                rcm.setHiddenFunction(nvlOr(tpl.getHiddenFunction(), "TBC"));
                rcm.setDetectableSign(nvlOr(tpl.getDetectableSign(), "TBC"));
                rcm.setPfInterval(nvlOr(tpl.getPfInterval(), ""));
                rcm.setPfBasis(nvlOr(tpl.getPfBasis(), ""));
                rcm.setStateTaskApplicable(nvlOr(tpl.getStateTaskApplicable(), "TBC"));
                rcm.setStateTaskDesc(tpl.getStateTaskDesc());
                rcm.setRestoreTaskApplicable(nvlOr(tpl.getRestoreTaskApplicable(), "TBC"));
                rcm.setRestoreTaskDesc(tpl.getRestoreTaskDesc());
                rcm.setReplaceTaskApplicable(nvlOr(tpl.getReplaceTaskApplicable(), "TBC"));
                rcm.setReplaceTaskDesc(tpl.getReplaceTaskDesc());
                rcm.setHiddenTestReq(tpl.getHiddenTestReq());
                rcm.setNoTaskDisposal(tpl.getNoTaskDisposal());
                rcm.setFinalStrategy(nvlOr(tpl.getFinalStrategy(), "TO_REVIEW"));
                rcm.setStrategyBasis(nvlOr(tpl.getStrategyBasis(), ""));
                rcm.setInitCycle(nvlOr(tpl.getInitCycle(), ""));
                rcm.setCycleBasis(nvlOr(tpl.getCycleBasis(), ""));
                rcm.setVerifyMetric(nvlOr(tpl.getVerifyMetric(), ""));
            } catch (JsonProcessingException e) {
                throw new BizException("RCM_TPL_JSON_INVALID",
                        "内置 RCM 决策 JSON 解析失败：" + e.getOriginalMessage());
            }
        } else {
            applyUndecidedDefaults(rcm);
        }
        rcm.setStatus("DRAFT");
        rcm.setRev(0);
        rcm.setDeleted(0);
        rcm.setTaskNos(null);
        rcm.setReviewResult(null);
        rcm.setReviewerId(null);
        rcm.setReviewDate(null);
        rcmMapper.insert(rcm);
        AuditContext.bizNo(rcm.getRcmNo());
        return rcmMapper.selectById(rcm.getId());
    }

    private void applyUndecidedDefaults(RcmDecision rcm) {
        rcm.setConsequenceType("TBC");
        rcm.setSafetyEnvConsequence("TBC");
        rcm.setHiddenFunction("TBC");
        rcm.setDetectableSign("TBC");
        rcm.setPfInterval("");
        rcm.setPfBasis("");
        rcm.setStateTaskApplicable("TBC");
        rcm.setRestoreTaskApplicable("TBC");
        rcm.setReplaceTaskApplicable("TBC");
        rcm.setFinalStrategy("TO_REVIEW");
        rcm.setStrategyBasis("");
        rcm.setInitCycle("");
        rcm.setCycleBasis("");
        rcm.setVerifyMetric("");
        rcm.setHiddenTestReq("");
        rcm.setNoTaskDisposal("");
        rcm.setStateTaskDesc("");
        rcm.setRestoreTaskDesc("");
        rcm.setReplaceTaskDesc("");
    }

    private static String nvlOr(String v, String fallback) {
        return v == null || v.isBlank() ? fallback : v.trim();
    }

    private RcmDecision editable(Long id) {
        RcmDecision rcm = get(id);
        String st = rcm.getStatus();
        if (!"DRAFT".equals(st) && !"RETURNED".equals(st)) {
            throw new BizException("RCM_NOT_EDITABLE", "当前状态（" + st + "）不可编辑，仅草稿/退回件可修改");
        }
        return rcm;
    }

    /** 把第 step 步的字段从 patch 拷到 rcm */
    private static void applyStep(RcmDecision rcm, int step, RcmDecision patch) {
        switch (step) {
            case 1 -> rcm.setConsequenceType(patch.getConsequenceType());
            case 2 -> rcm.setSafetyEnvConsequence(patch.getSafetyEnvConsequence());
            case 3 -> {
                rcm.setHiddenFunction(patch.getHiddenFunction());
                rcm.setHiddenTestReq(patch.getHiddenTestReq());
            }
            case 4 -> rcm.setDetectableSign(patch.getDetectableSign());
            case 5 -> {
                rcm.setPfInterval(patch.getPfInterval());
                rcm.setPfBasis(patch.getPfBasis());
            }
            case 6 -> {
                rcm.setStateTaskApplicable(patch.getStateTaskApplicable());
                rcm.setStateTaskDesc(patch.getStateTaskDesc());
                rcm.setRestoreTaskApplicable(patch.getRestoreTaskApplicable());
                rcm.setRestoreTaskDesc(patch.getRestoreTaskDesc());
                rcm.setReplaceTaskApplicable(patch.getReplaceTaskApplicable());
                rcm.setReplaceTaskDesc(patch.getReplaceTaskDesc());
                rcm.setNoTaskDisposal(patch.getNoTaskDisposal());
            }
            case 7 -> {
                rcm.setFinalStrategy(patch.getFinalStrategy());
                rcm.setStrategyBasis(patch.getStrategyBasis());
                rcm.setInitCycle(patch.getInitCycle());
                rcm.setCycleBasis(patch.getCycleBasis());
                rcm.setVerifyMetric(patch.getVerifyMetric());
            }
            default -> throw new BizException("RCM_STEP_INVALID", "步骤号须在 1~7 之间，当前=" + step);
        }
    }

    /** 校验器统一入口（保留供其他服务/单测复用；submit 内联同逻辑以便记录审计快照） */
    void validate(RcmDecision rcm) {
        ValidationResult result = validatorRegistry.validate(ValidatorGroup.SUBMIT, rcm, contextFor(rcm));
        if (result.blocked()) {
            throw new ValidationException(result.violations());
        }
    }

    private static String join(String a, String b) {
        if (a == null && b == null) return "";
        if (a == null) return b;
        if (b == null) return a;
        return a + " / " + b;
    }
}
