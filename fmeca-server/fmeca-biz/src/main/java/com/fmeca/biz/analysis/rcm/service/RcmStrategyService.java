package com.fmeca.biz.analysis.rcm.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.biz.analysis.rcm.entity.StrategyCycleHist;
import com.fmeca.biz.analysis.rcm.mapper.RcmStrategyMapper;
import com.fmeca.biz.analysis.rcm.mapper.StrategyCycleHistMapper;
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
import com.fmeca.framework.validation.ValidatorContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 策略与周期（M3-05）。
 *
 * <ul>
 *   <li>一条 RCM 可派生多条策略；编号 ST-{n} 厂内全局；</li>
 *   <li>从 RCM 自动带出 rcm_no / fm_no / equipment_id，无需手工抄写；</li>
 *   <li>周期模型 10 种单位，后四种（RUN_HOUR/CYCLE_COUNT/EVENT/STATE）必填计量来源与累计值；</li>
 *   <li>周期调整必须写理由，写 strategy_cycle_hist（原周期→新周期→依据→日期→来源）；</li>
 *   <li>warn_window_enough=N 的策略不允许提交评审（StWarnWindowGate）。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class RcmStrategyService {

    private final RcmStrategyMapper strategyMapper;
    private final StrategyCycleHistMapper cycleHistMapper;
    private final RcmDecisionService rcmService;
    private final NoGenerator noGenerator;
    private final ValidatorRegistry validatorRegistry;
    private final UserFacade userFacade;

    public List<RcmStrategy> list(Long rcmId, String status) {
        LambdaQueryWrapper<RcmStrategy> qw = new LambdaQueryWrapper<>();
        if (rcmId != null) {
            qw.eq(RcmStrategy::getRcmId, rcmId);
        }
        if (status != null && !status.isBlank()) {
            qw.eq(RcmStrategy::getStatus, status.trim().toUpperCase());
        }
        qw.orderByAsc(RcmStrategy::getStNo);
        return strategyMapper.selectList(qw);
    }

    public RcmStrategy get(Long id) {
        RcmStrategy st = strategyMapper.selectById(id);
        if (st == null) {
            throw new BizException("STRATEGY_NOT_FOUND", "策略不存在：" + id);
        }
        return st;
    }

    /** 周期变更历史（留痕查询） */
    public List<StrategyCycleHist> cycleHistory(Long strategyId) {
        return cycleHistMapper.selectList(new LambdaQueryWrapper<StrategyCycleHist>()
                .eq(StrategyCycleHist::getStrategyId, strategyId)
                .orderByDesc(StrategyCycleHist::getChangedAt));
    }

    /** 从 RCM 派生一条策略：编号/关联自动带全；输入字段满足 SAVE 校验时直接落库 */
    @Audit(bizType = "ST", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public RcmStrategy createFromRcm(Long rcmId, RcmStrategy input) {
        RcmDecision rcm = rcmService.get(rcmId);
        RcmStrategy st = input == null ? new RcmStrategy() : input;
        st.setId(null);
        st.setStNo(noGenerator.next(SeqKey.ST, null));
        st.setRcmId(rcm.getId());
        st.setRcmNo(rcm.getRcmNo());
        st.setFmNo(rcm.getFmNo());
        st.setEquipmentId(rcm.getEquipmentId());
        if (st.getTaskType() == null) st.setTaskType("PERIODIC_INSPECT");
        if (st.getTaskName() == null) st.setTaskName("");
        if (st.getTargetPoint() == null) st.setTargetPoint("");
        if (st.getApplicable() == null) st.setApplicable("VFY");
        if (st.getEffectiveBasis() == null) st.setEffectiveBasis("");
        if (st.getCycleUnit() == null) st.setCycleUnit("MONTH");
        if (st.getCycleValue() == null) st.setCycleValue(BigDecimal.ONE);
        if (st.getCycleBasis() == null) st.setCycleBasis("");
        if (st.getPfInterval() == null) st.setPfInterval("");
        if (st.getWarnWindowEnough() == null) st.setWarnWindowEnough("VFY");
        if (st.getVerifyMetric() == null) st.setVerifyMetric("");
        if (st.getVerifyTarget() == null) st.setVerifyTarget("");
        // 创建时给出实质内容（任务名非占位）即执行 SAVE 校验，保证计量/依据纪律前置
        if (st.getTaskName() != null && !st.getTaskName().isBlank()) {
            validateSave(st);
        }
        st.setStatus("DRAFT");
        st.setRev(0);
        st.setDeleted(0);
        strategyMapper.insert(st);
        AuditContext.bizNo(st.getStNo());
        return strategyMapper.selectById(st.getId());
    }

    /** 编辑策略：仅 DRAFT/RETURNED；SAVE 校验（计量来源/依据必填） */
    @Audit(bizType = "ST", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public RcmStrategy update(Long id, RcmStrategy patch) {
        RcmStrategy st = editable(id);
        if (patch == null) {
            throw new BizException("STRATEGY_EMPTY", "策略数据为空");
        }
        // 关联与编号不可改
        patch.setId(st.getId());
        patch.setStNo(st.getStNo());
        patch.setRcmId(st.getRcmId());
        patch.setRcmNo(st.getRcmNo());
        patch.setFmNo(st.getFmNo());
        patch.setEquipmentId(st.getEquipmentId());
        patch.setStatus(st.getStatus());
        patch.setRev(st.getRev());
        patch.setDeleted(st.getDeleted());
        validateSave(patch);
        AuditContext.snapshotBefore(st);
        AuditContext.bizNo(st.getStNo());
        strategyMapper.updateById(patch);
        return strategyMapper.selectById(id);
    }

    /**
     * 周期调整（FR-5.6）：理由必填，写 strategy_cycle_hist（原周期→新周期→依据→日期→来源）。
     */
    @Audit(bizType = "ST", action = "UPDATE_CYCLE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public RcmStrategy adjustCycle(Long id, BigDecimal newCycle, String reason, String source) {
        RcmStrategy st = editable(id);
        if (newCycle == null || newCycle.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException("CYCLE_INVALID", "新周期必须大于 0");
        }
        if (reason == null || reason.isBlank()) {
            throw new BizException("CYCLE_REASON_REQUIRED", "调整周期必须填写理由（FR-5.6 周期调整留痕）");
        }
        String src = source == null || source.isBlank() ? "MANUAL" : source.trim().toUpperCase();
        if (!List.of("PILOT", "TRIAL", "REVIEW", "MANUAL").contains(src)) {
            throw new BizException("CYCLE_SOURCE_INVALID", "调整来源仅允许 PILOT/TRIAL/REVIEW/MANUAL");
        }
        AuditContext.snapshotBefore(st);
        AuditContext.bizNo(st.getStNo());
        BigDecimal oldCycle = st.getCycleValue();
        st.setCycleValue(newCycle);
        strategyMapper.updateById(st);
        StrategyCycleHist hist = new StrategyCycleHist();
        hist.setFactoryId(st.getFactoryId());
        hist.setStrategyId(st.getId());
        hist.setOldCycle(oldCycle);
        hist.setNewCycle(newCycle);
        hist.setCycleUnit(st.getCycleUnit());
        hist.setReason(reason.trim());
        hist.setSource(src);
        hist.setChangedBy(userFacade.currentUserId());
        hist.setRev(0);
        hist.setDeleted(0);
        cycleHistMapper.insert(hist);
        return strategyMapper.selectById(id);
    }

    /** 提交评审：SUBMIT 校验（预警窗口/依据）+ 状态机 + @Audit */
    @Audit(bizType = "ST", action = "SUBMIT", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public RcmStrategy submit(Long id) {
        RcmStrategy st = get(id);
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(st.getStatus()), DocEvent.SUBMIT);
        validateSubmit(st);
        AuditContext.snapshotBefore(st);
        AuditContext.bizNo(st.getStNo());
        st.setStatus(target.name());
        strategyMapper.updateById(st);
        return strategyMapper.selectById(id);
    }

    /**
     * 一键完成（M7 简易工具）：DRAFT/RETURNED → APPROVED，跳过 PENDING。
     * 复用 SUBMIT 校验（周期依据/预警窗口）；允许编制人即完成人。
     */
    @Audit(bizType = "ST", action = "FINISH", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public RcmStrategy finish(Long id) {
        RcmStrategy st = get(id);
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(st.getStatus()), DocEvent.FINISH);
        validateSubmit(st);
        Long currentUserId = userFacade.currentUserId();
        AuditContext.snapshotBefore(st);
        AuditContext.bizNo(st.getStNo());
        st.setStatus(target.name());
        st.setApproverId(currentUserId);
        st.setApproveDate(LocalDate.now());
        strategyMapper.updateById(st);
        return strategyMapper.selectById(id);
    }

    /** 批准：仅 PENDING；编制人不能批准自己编制的策略 */
    @Audit(bizType = "ST", action = "APPROVE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public RcmStrategy approve(Long id) {
        RcmStrategy st = get(id);
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(st.getStatus()), DocEvent.APPROVE);
        Long currentUserId = userFacade.currentUserId();
        if (currentUserId != null && currentUserId.equals(st.getCreatedBy())) {
            throw new BizException("APPROVER_SAME_AS_AUTHOR", "编制人不能批准自己编制的策略");
        }
        AuditContext.snapshotBefore(st);
        AuditContext.bizNo(st.getStNo());
        st.setStatus(target.name());
        st.setApproverId(currentUserId);
        st.setApproveDate(LocalDate.now());
        strategyMapper.updateById(st);
        return strategyMapper.selectById(id);
    }

    /** 退回：仅 PENDING；理由必填并落 remark */
    @Audit(bizType = "ST", action = "REJECT", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public RcmStrategy reject(Long id, String reason) {
        RcmStrategy st = get(id);
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(st.getStatus()), DocEvent.REJECT);
        if (reason == null || reason.isBlank()) {
            throw new BizException("REJECT_REASON_REQUIRED", "退回必须填写理由");
        }
        AuditContext.snapshotBefore(st);
        AuditContext.bizNo(st.getStNo());
        st.setStatus(target.name());
        st.setRemark(reason.trim());
        strategyMapper.updateById(st);
        return strategyMapper.selectById(id);
    }

    private void validateSave(RcmStrategy st) {
        ValidationResult result = validatorRegistry.validate(
                ValidatorGroup.SAVE, st, (ValidatorContext) null);
        if (result.blocked()) {
            throw new ValidationException(result.violations());
        }
    }

    private void validateSubmit(RcmStrategy st) {
        List<com.fmeca.framework.validation.Violation> all = new java.util.ArrayList<>(
                validatorRegistry.validate(ValidatorGroup.SAVE, st, (ValidatorContext) null).violations());
        all.addAll(validatorRegistry.validate(ValidatorGroup.SUBMIT, st, (ValidatorContext) null).violations());
        ValidationResult result = new ValidationResult(all);
        if (result.blocked()) {
            throw new ValidationException(result.violations());
        }
    }

    private RcmStrategy editable(Long id) {
        RcmStrategy st = get(id);
        String stat = st.getStatus();
        if (!"DRAFT".equals(stat) && !"RETURNED".equals(stat)) {
            throw new BizException("STRATEGY_NOT_EDITABLE", "当前状态（" + stat + "）不可编辑，仅草稿/退回件可修改");
        }
        return st;
    }
}
