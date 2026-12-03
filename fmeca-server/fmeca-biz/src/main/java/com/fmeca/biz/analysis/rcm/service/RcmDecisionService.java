package com.fmeca.biz.analysis.rcm.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.service.FmRecordService;
import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.mapper.RcmDecisionMapper;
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
 * RCM 决策（M3-02 骨架）——本卡只落实模型、编号与"转 RCM"最小能力，
 * 7 步向导（M3-03）、校验器（M3-04）、反查（M3-04）在后续卡补齐。
 *
 * - 一条 FMEA 失效模式对应一条 RCM（uk_rcm_fm，重复由 DB 唯一键拒绝）；
 * - 编号 RCM-{n} 厂内全局（SeqKey.RCM，GLOBAL 模式）；
 * - 转 RCM 自动带出功能/性能标准与失效模式快照、设备/部件编号，无需手工抄写。
 */
@Service
@RequiredArgsConstructor
public class RcmDecisionService {

    private final RcmDecisionMapper rcmMapper;
    private final FmRecordService fmRecordService;
    private final NoGenerator noGenerator;

    /** 按编号/设备查询（M3-02 骨架：状态筛选与列表） */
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
     * 从 FMEA 行转 RCM（M3-02 最小实现）。
     * 带出功能/标准快照与失效模式快照、设备/部件/FMEA 编号；
     * 其余决策字段由 M3-03 向导补齐，此处给合法占位值满足 NOT NULL 与 CHECK。
     */
    @Audit(bizType = "RCM", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public RcmDecision createFromFm(Long fmId, RcmDecision input) {
        FmRecord fm = fmRecordService.get(fmId);
        RcmDecision rcm = input == null ? new RcmDecision() : input;
        rcm.setId(null);
        rcm.setRcmNo(noGenerator.next(SeqKey.RCM, null));
        rcm.setFmId(fm.getId());
        rcm.setFmNo(fm.getFmNo());
        rcm.setEquipmentId(fm.getEquipmentId());
        rcm.setComponentId(fm.getComponentId());
        rcm.setFuncStdSnapshot(join(fm.getFunctionDesc(), fm.getPerfStd()));
        rcm.setFailureModeSnapshot(join(fm.getFailureMode(), fm.getFailureCause()));
        if (rcm.getConsequenceType() == null) rcm.setConsequenceType("OPS");
        if (rcm.getSafetyEnvConsequence() == null) rcm.setSafetyEnvConsequence("N");
        if (rcm.getHiddenFunction() == null) rcm.setHiddenFunction("N");
        if (rcm.getDetectableSign() == null) rcm.setDetectableSign("N");
        if (rcm.getPfInterval() == null) rcm.setPfInterval("");
        rcm.setStateTaskApplicable(defaultApplicable(rcm.getStateTaskApplicable()));
        rcm.setRestoreTaskApplicable(defaultApplicable(rcm.getRestoreTaskApplicable()));
        rcm.setReplaceTaskApplicable(defaultApplicable(rcm.getReplaceTaskApplicable()));
        if (rcm.getFinalStrategy() == null) rcm.setFinalStrategy("TO_REVIEW");
        if (rcm.getStrategyBasis() == null) rcm.setStrategyBasis("");
        if (rcm.getInitCycle() == null) rcm.setInitCycle("");
        if (rcm.getCycleBasis() == null) rcm.setCycleBasis("");
        if (rcm.getVerifyMetric() == null) rcm.setVerifyMetric("");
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

    private static String defaultApplicable(String v) {
        return v == null || v.isBlank() ? "VFY" : v;
    }

    private static String join(String a, String b) {
        if (a == null && b == null) return "";
        if (a == null) return b;
        if (b == null) return a;
        return a + " / " + b;
    }
}
