package com.fmeca.biz.analysis.rcm.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.biz.analysis.rcm.mapper.RcmStrategyMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 策略与周期（M3-02 骨架）——本卡只落实模型与最小 create，
 * 周期模型、留痕、P-F 校验（FR-5）在 M3-05 补齐。
 *
 * - 一条 RCM 可派生多条策略；编号 ST-{n} 厂内全局；
 * - 从 RCM 自动带出 rcm_no / fm_no / equipment_id，无需手工抄写。
 */
@Service
@RequiredArgsConstructor
public class RcmStrategyService {

    private final RcmStrategyMapper strategyMapper;
    private final RcmDecisionService rcmService;
    private final NoGenerator noGenerator;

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

    /** 从 RCM 派生一条策略（M3-02 最小实现） */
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
        if (st.getApplicable() == null) st.setApplicable("Y");
        if (st.getEffectiveBasis() == null) st.setEffectiveBasis("");
        if (st.getCycleUnit() == null) st.setCycleUnit("MONTH");
        if (st.getCycleValue() == null) st.setCycleValue(java.math.BigDecimal.ONE);
        if (st.getCycleBasis() == null) st.setCycleBasis("");
        if (st.getPfInterval() == null) st.setPfInterval("");
        if (st.getWarnWindowEnough() == null) st.setWarnWindowEnough("VFY");
        if (st.getVerifyMetric() == null) st.setVerifyMetric("");
        if (st.getVerifyTarget() == null) st.setVerifyTarget("");
        st.setStatus("DRAFT");
        st.setRev(0);
        st.setDeleted(0);
        strategyMapper.insert(st);
        AuditContext.bizNo(st.getStNo());
        return strategyMapper.selectById(st.getId());
    }
}
