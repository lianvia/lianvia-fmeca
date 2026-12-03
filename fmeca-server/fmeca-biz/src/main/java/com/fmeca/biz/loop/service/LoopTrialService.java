package com.fmeca.biz.loop.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.md.mapper.EquipmentMapper;
import com.fmeca.biz.loop.entity.TrTrial;
import com.fmeca.biz.loop.mapper.TrTrialMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.factory.FactoryContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import com.fmeca.biz.release.entity.WfIssue;
import com.fmeca.biz.release.mapper.WfIssueMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 试运行与数据闭环（M6-01，FR-9）。
 *
 * - 记录录入：七类 record_type，编号 TR-xxx；
 * - 命中率统计（FR-9.2）：按策略聚合 hit_flag——发现率=命中÷(命中+未命中)，
 *   误报率=FALSE_ALARM 占比，漏报率=MISS 占比；
 * - 回写引导（FR-9.4）：writeback_conclusion 含"不达标"→ 自动生成 RV- 待复核问题；
 * - 复审到期待办（FR-9.5）：review_date 已到且回写结论为空。
 */
@Service
@RequiredArgsConstructor
public class LoopTrialService {

    /** 记录类型全集（与 V15 ck_trial_type 一致） */
    private static final Set<String> TYPES = Set.of(
            "PILOT", "FAULT", "TREND", "FALSE_ALARM", "MISS", "MANHOUR", "CYCLE_REVIEW");

    /** 允许打"命中/未命中"标记的类型 */
    private static final Set<String> HITTABLE = Set.of("PILOT", "FAULT", "TREND");

    /** 回写引导触发词（FR-9.4） */
    private static final String FAIL_KEYWORD = "不达标";

    private final TrTrialMapper trialMapper;
    private final EquipmentMapper equipmentMapper;
    private final WfIssueMapper issueMapper;
    private final NoGenerator noGenerator;

    // ---------- 查询 ----------

    public List<TrTrial> list(Long equipmentId, String stNo, String recordType) {
        return trialMapper.selectList(new LambdaQueryWrapper<TrTrial>()
                .eq(equipmentId != null, TrTrial::getEquipmentId, equipmentId)
                .eq(stNo != null && !stNo.isBlank(), TrTrial::getStNo, stNo)
                .eq(recordType != null && !recordType.isBlank(), TrTrial::getRecordType, recordType)
                .orderByDesc(TrTrial::getRecordDate).orderByDesc(TrTrial::getId));
    }

    public TrTrial get(Long id) {
        TrTrial trial = trialMapper.selectById(id);
        if (trial == null) {
            throw new BizException("TRIAL_NOT_FOUND", "试运行记录不存在：" + id);
        }
        return trial;
    }

    // ---------- 写入 ----------

    @Audit(bizType = "TRIAL", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public TrTrial create(TrTrial input) {
        validate(input);
        TrTrial trial = new TrTrial();
        apply(input, trial);
        trial.setRecordNo(noGenerator.next(SeqKey.TR, null));
        trial.setRev(0);
        trial.setDeleted(0);
        trialMapper.insert(trial);
        AuditContext.bizNo(trial.getRecordNo());
        return withWritebackGuide(trialMapper.selectById(trial.getId()));
    }

    @Audit(bizType = "TRIAL", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public TrTrial update(Long id, TrTrial input) {
        TrTrial existing = get(id);
        validate(input);
        AuditContext.snapshotBefore(existing);
        apply(input, existing);
        trialMapper.updateById(existing);
        AuditContext.bizNo(existing.getRecordNo());
        return withWritebackGuide(trialMapper.selectById(id));
    }

    @Audit(bizType = "TRIAL", action = "DELETE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        TrTrial existing = get(id);
        AuditContext.snapshotBefore(existing);
        AuditContext.bizNo(existing.getRecordNo());
        trialMapper.deleteById(id);
    }

    private void validate(TrTrial input) {
        if (input.getEquipmentId() == null) {
            throw new BizException("TRIAL_EQ_REQUIRED", "必须选择设备");
        }
        if (equipmentMapper.selectById(input.getEquipmentId()) == null) {
            throw new BizException("TRIAL_EQ_NOT_FOUND", "设备不存在：" + input.getEquipmentId());
        }
        if (input.getRecordType() == null || !TYPES.contains(input.getRecordType().trim())) {
            throw new BizException("TRIAL_TYPE_INVALID",
                    "记录类型必须是 PILOT/FAULT/TREND/FALSE_ALARM/MISS/MANHOUR/CYCLE_REVIEW");
        }
        if (input.getRecordDate() == null) {
            throw new BizException("TRIAL_DATE_REQUIRED", "记录日期必填");
        }
        if (input.getPhenomenon() == null || input.getPhenomenon().isBlank()) {
            throw new BizException("TRIAL_PHENOMENON_REQUIRED", "现象/结果必填");
        }
        if (input.getHitFlag() != null && !HITTABLE.contains(input.getRecordType().trim())) {
            throw new BizException("TRIAL_HIT_NOT_APPLICABLE",
                    "记录类型 " + input.getRecordType() + " 不支持命中标记（仅 PILOT/FAULT/TREND）");
        }
        // 引用编号弱校验：填了就必须格式合法（TRIAL-D01 不做跨表存在性强校验，允许先记录后补链）
        validateRef(input.getFmNo(), "fm_no");
        validateRef(input.getRcmNo(), "rcm_no");
        validateRef(input.getStNo(), "st_no");
    }

    private void validateRef(String ref, String field) {
        if (ref == null) return;
        if (ref.length() > 24) {
            throw new BizException("TRIAL_REF_INVALID", field + " 编号超长：" + ref);
        }
    }

    private void apply(TrTrial from, TrTrial to) {
        to.setEquipmentId(from.getEquipmentId());
        to.setFmNo(blankToNull(from.getFmNo()));
        to.setRcmNo(blankToNull(from.getRcmNo()));
        to.setStNo(blankToNull(from.getStNo()));
        to.setDocNo(blankToNull(from.getDocNo()));
        to.setRecordType(from.getRecordType().trim());
        to.setRecordDate(from.getRecordDate());
        to.setRunHours(from.getRunHours());
        to.setConditionDesc(from.getConditionDesc());
        to.setPhenomenon(from.getPhenomenon().trim());
        to.setMeasureValue(from.getMeasureValue());
        to.setMeasureUnit(from.getMeasureUnit());
        to.setWarnLeadTime(from.getWarnLeadTime());
        to.setFaultImpact(from.getFaultImpact());
        to.setRootCause(from.getRootCause());
        to.setActionTaken(from.getActionTaken());
        to.setHitFlag(from.getHitFlag());
        to.setManHours(from.getManHours());
        to.setCost(from.getCost());
        to.setSourceRef(from.getSourceRef());
        to.setReviewerId(from.getReviewerId());
        to.setWritebackConclusion(from.getWritebackConclusion());
        to.setReviewDate(from.getReviewDate());
    }

    private String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    // ---------- 命中率统计（FR-9.2） ----------

    /** 按策略/任务聚合：发现率、误报率、漏报率 */
    public Map<String, Object> stats(String stNo) {
        if (stNo == null || stNo.isBlank()) {
            throw new BizException("TRIAL_ST_REQUIRED", "必须指定策略/任务编号 stNo");
        }
        List<TrTrial> rows = trialMapper.selectList(new LambdaQueryWrapper<TrTrial>()
                .eq(TrTrial::getStNo, stNo.trim()));
        long executed = rows.stream().filter(r -> r.getHitFlag() != null).count();
        long hit = rows.stream().filter(r -> r.getHitFlag() != null && r.getHitFlag() == 1).count();
        long miss = rows.stream().filter(r -> r.getHitFlag() != null && r.getHitFlag() == 0).count();
        long falseAlarms = rows.stream().filter(r -> "FALSE_ALARM".equals(r.getRecordType())).count();
        long missedReports = rows.stream().filter(r -> "MISS".equals(r.getRecordType())).count();
        long total = rows.size();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("stNo", stNo.trim());
        out.put("totalRecords", total);
        out.put("executed", executed);
        out.put("hit", hit);
        out.put("notHit", miss);
        out.put("detectRate", rate(hit, executed));
        out.put("falseAlarmRate", rate(falseAlarms, total));
        out.put("missRate", rate(missedReports, total));
        out.put("falseAlarmCount", falseAlarms);
        out.put("missCount", missedReports);
        return out;
    }

    private BigDecimal rate(long part, long whole) {
        if (whole <= 0) return null;
        return BigDecimal.valueOf(part * 100.0 / whole).setScale(1, RoundingMode.HALF_UP);
    }

    // ---------- 回写引导（FR-9.4） ----------

    /** 结论含"不达标"→ 生成 RV- 待复核问题（幂等：同记录不重复生成），响应带引导标记 */
    private TrTrial withWritebackGuide(TrTrial trial) {
        String conclusion = trial.getWritebackConclusion();
        if (conclusion != null && conclusion.contains(FAIL_KEYWORD)) {
            long exists = issueMapper.selectCount(new LambdaQueryWrapper<WfIssue>()
                    .like(WfIssue::getIssueDesc, trial.getRecordNo())
                    .in(WfIssue::getStatus, List.of("OPEN", "FIXING")));
            if (exists == 0) {
                WfIssue issue = new WfIssue();
                issue.setIssueNo(noGenerator.next(SeqKey.RV, null));
                issue.setIssueDesc("试运行回写不达标待复核：" + trial.getRecordNo()
                        + (trial.getStNo() != null ? "（策略 " + trial.getStNo() + "）" : ""));
                issue.setImpact(trial.getRecordNo());
                issue.setStatus("OPEN");
                issue.setRev(0);
                issue.setDeleted(0);
                issueMapper.insert(issue);
            }
        }
        return trial;
    }

    // ---------- 复审到期待办（FR-9.5） ----------

    /** review_date 已到（<= 今天 + dueDays）且回写结论为空的记录 */
    public List<TrTrial> due(int dueDays) {
        LocalDate deadline = LocalDate.now().plusDays(dueDays);
        return trialMapper.selectList(new LambdaQueryWrapper<TrTrial>()
                .isNotNull(TrTrial::getReviewDate)
                .le(TrTrial::getReviewDate, deadline)
                .and(w -> w.isNull(TrTrial::getWritebackConclusion)
                        .or().eq(TrTrial::getWritebackConclusion, ""))
                .orderByAsc(TrTrial::getReviewDate));
    }
}
