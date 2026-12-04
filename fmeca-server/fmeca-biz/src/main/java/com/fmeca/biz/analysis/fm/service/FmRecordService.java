package com.fmeca.biz.analysis.fm.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.entity.FmScore;
import com.fmeca.biz.analysis.fm.mapper.FmRecordMapper;
import com.fmeca.biz.analysis.fm.mapper.FmScoreMapper;
import com.fmeca.biz.analysis.fm.risk.RiskCalculator;
import com.fmeca.biz.analysis.fm.risk.RiskResult;
import com.fmeca.biz.analysis.fm.risk.RiskThresholdProvider;
import com.fmeca.biz.analysis.fm.validator.FmeaValidationContext;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.mapper.EquipmentMapper;
import com.fmeca.biz.analysis.sod.service.SodService;
import com.fmeca.biz.support.doc.DocEvent;
import com.fmeca.biz.support.doc.DocStateMachine;
import com.fmeca.biz.support.doc.DocStatus;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.param.ParamFacade;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import com.fmeca.framework.sys.facade.UserFacade;
import com.fmeca.framework.validation.ValidationException;
import com.fmeca.framework.validation.ValidationResult;
import com.fmeca.framework.validation.ValidatorGroup;
import com.fmeca.framework.validation.ValidatorRegistry;
import com.fmeca.framework.validation.Violation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 功能与 FMEA（M2-01）——模型与基础 CRUD，不含业务规则。
 *
 * - 编号 FM-{3位} 厂内全局，由编号服务生成；
 * - rpn / retest_rpn 是数据库生成列，实体只读，接口传入一律忽略；
 * - risk_level / need_rcm / action_priority / high_severity 在保存时由 RiskCalculator 按
 *   当前工厂阈值计算并落库，不接受前端传值；
 * - 设备/部件归属在创建后不可改（改归属等于换一条分析对象）。
 */
@Service
@RequiredArgsConstructor
public class FmRecordService {

    private final FmRecordMapper fmRecordMapper;
    private final FmScoreMapper fmScoreMapper;
    private final NoGenerator noGenerator;
    private final RiskThresholdProvider riskThresholdProvider;
    private final ValidatorRegistry validatorRegistry;
    private final EquipmentMapper equipmentMapper;
    private final ParamFacade paramFacade;
    private final SodService sodService;
    private final UserFacade userFacade;

    /** 分页：设备 / 部件 / 风险等级 / 是否需 RCM / 状态 / 关键字（M2-09） */
    public Page<FmRecord> page(long current, long size, Long equipmentId, Long componentId,
                               String riskLevel, String needRcm, String status, String keyword) {
        return fmRecordMapper.selectPage(new Page<>(current, size),
                filterQuery(equipmentId, componentId, riskLevel, needRcm, status, keyword));
    }

    /** 列表（不分页）：供 M2-09 分组列表与导出复用同一套筛选与排序 */
    public List<FmRecord> list(Long equipmentId, Long componentId,
                               String riskLevel, String needRcm, String status, String keyword) {
        return fmRecordMapper.selectList(
                filterQuery(equipmentId, componentId, riskLevel, needRcm, status, keyword));
    }

    /**
     * 统一筛选与排序：默认"高严重度优先"，再按 RPN 降序，最后按编号。
     * 高严重度记录不会被低 RPN 平均掉（01 §7.2 / U3）。
     */
    private LambdaQueryWrapper<FmRecord> filterQuery(Long equipmentId, Long componentId,
                                                     String riskLevel, String needRcm,
                                                     String status, String keyword) {
        LambdaQueryWrapper<FmRecord> qw = new LambdaQueryWrapper<>();
        if (equipmentId != null) {
            qw.eq(FmRecord::getEquipmentId, equipmentId);
        }
        if (componentId != null) {
            qw.eq(FmRecord::getComponentId, componentId);
        }
        if (riskLevel != null && !riskLevel.isBlank()) {
            qw.eq(FmRecord::getRiskLevel, riskLevel.trim().toUpperCase());
        }
        if (needRcm != null && !needRcm.isBlank()) {
            qw.eq(FmRecord::getNeedRcm, needRcm.trim().toUpperCase());
        }
        if (status != null && !status.isBlank()) {
            qw.eq(FmRecord::getStatus, status.trim().toUpperCase());
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            qw.and(w -> w.like(FmRecord::getFmNo, k)
                    .or().like(FmRecord::getFailureMode, k)
                    .or().like(FmRecord::getFailureCause, k));
        }
        qw.orderByDesc(FmRecord::getHighSeverity)
                .orderByDesc(FmRecord::getRpn)
                .orderByAsc(FmRecord::getFmNo);
        return qw;
    }

    /** 某设备下的全部 FMEA（宽表页按设备加载） */
    public List<FmRecord> listByEquipment(Long equipmentId) {
        return fmRecordMapper.selectList(new LambdaQueryWrapper<FmRecord>()
                .eq(FmRecord::getEquipmentId, equipmentId)
                .orderByAsc(FmRecord::getFmNo));
    }

    public FmRecord get(Long id) {
        FmRecord fm = fmRecordMapper.selectById(id);
        if (fm == null) {
            throw new BizException("FM_NOT_FOUND", "FMEA 记录不存在：" + id);
        }
        return fm;
    }

    @Audit(bizType = "FM", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public FmRecord create(FmRecord input) {
        return doCreate(input, null);
    }

    /**
     * 导入通道（M5-01）：与 create 同一套校验、风险计算与评分落档；
     * 存量 Excel 的 FMEA 编号原样保留，空则走编号服务生成。
     */
    public FmRecord createImported(FmRecord input, String forcedFmNo) {
        return doCreate(input, forcedFmNo);
    }

    private FmRecord doCreate(FmRecord input, String forcedFmNo) {
        if (input.getEquipmentId() == null || input.getComponentId() == null) {
            throw new BizException("FM_REF_REQUIRED", "必须选择设备与部件");
        }
        requireBasics(input);

        FmRecord fm = new FmRecord();
        fm.setEquipmentId(input.getEquipmentId());
        fm.setComponentId(input.getComponentId());
        applyEditable(input, fm);
        applyCriteriaVersion(fm);
        applyReduceRate(fm);
        validateSave(fm);
        applyRisk(fm);
        fm.setStatus("DRAFT");
        fm.setRev(0);
        fm.setDeleted(0);
        // 导入通道优先保留 Excel 原编号（唯一性兜底校验），否则走编号服务
        fm.setFmNo(forcedFmNo == null || forcedFmNo.isBlank()
                ? noGenerator.next(SeqKey.FM, null)
                : assertFmNoUnique(forcedFmNo.trim()));
        fmRecordMapper.insert(fm);
        AuditContext.bizNo(fm.getFmNo());
        // 读回生成列 rpn
        FmRecord saved = fmRecordMapper.selectById(fm.getId());
        // 创建时即打了分：落首轮评分；若同时填了复评则落第 2 轮
        recordScore(saved, 1, saved.getS(), saved.getO(), saved.getD());
        recordScore(saved, 2, saved.getRetestS(), saved.getRetestO(), saved.getRetestD());
        return saved;
    }

    @Audit(bizType = "FM", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public FmRecord update(Long id, FmRecord input) {
        FmRecord old = get(id);
        if (input.getFmNo() != null && !input.getFmNo().isBlank()
                && !input.getFmNo().trim().equals(old.getFmNo())) {
            throw new BizException("FM_NO_IMMUTABLE", "FMEA 编号不允许修改：" + old.getFmNo());
        }
        if ((input.getEquipmentId() != null && !input.getEquipmentId().equals(old.getEquipmentId()))
                || (input.getComponentId() != null && !input.getComponentId().equals(old.getComponentId()))) {
            throw new BizException("FM_REF_IMMUTABLE", "设备/部件不允许改挂，请新建记录");
        }
        Integer oldS = old.getS();
        Integer oldO = old.getO();
        Integer oldD = old.getD();
        Integer oldRetestS = old.getRetestS();
        Integer oldRetestO = old.getRetestO();
        Integer oldRetestD = old.getRetestD();
        // 编辑前状态与业务字段快照：用于"退回后自动转草稿"和 D1"已批准不可编辑"守卫
        String oldStatus = old.getStatus();
        FmRecord beforeEdit = new FmRecord();
        applyEditable(old, beforeEdit);
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getFmNo());
        applyEditable(input, old);
        applyCriteriaVersion(old);
        applyReduceRate(old);
        boolean businessChanged = businessChanged(beforeEdit, old);
        // D1 收敛（M3-01）：已批准记录禁止直接改业务字段，必须走 revise 生成新草稿；
        // review_required 不再作为"可覆盖已批准数据"的许可（见 02 §6.1）。
        // 幂等保存（业务字段无变化）放行，避免前端整表回传时误伤。
        if (DocStatus.APPROVED.name().equals(oldStatus) && businessChanged) {
            throw new BizException("APPROVED_IMMUTABLE", "已批准记录不可直接编辑，请点击「发起修订」生成新草稿");
        }
        validateSave(old);
        applyRisk(old);
        if (DocStatus.RETURNED.name().equals(oldStatus)) {
            // 退回件被编辑即进入草稿（RETURNED + EDIT → DRAFT），下一步可重新提交
            old.setStatus(DocStateMachine.next(DocStatus.RETURNED, DocEvent.EDIT).name());
        }
        fmRecordMapper.updateById(old);
        FmRecord saved = fmRecordMapper.selectById(id);
        // 只有 S/O/D 实际变化才算一次"打分"，避免改其他字段就凭空多出评分记录
        boolean scoreChanged = !Objects.equals(oldS, saved.getS())
                || !Objects.equals(oldO, saved.getO())
                || !Objects.equals(oldD, saved.getD());
        if (scoreChanged) {
            recordScore(saved, 1, saved.getS(), saved.getO(), saved.getD());
        }
        // 复评分变化：单项变化也算触发（三项是否齐全由 RetestGate 把关）
        boolean retestChanged = !Objects.equals(oldRetestS, saved.getRetestS())
                || !Objects.equals(oldRetestO, saved.getRetestO())
                || !Objects.equals(oldRetestD, saved.getRetestD());
        if (retestChanged) {
            recordScore(saved, 2, saved.getRetestS(), saved.getRetestO(), saved.getRetestD());
        }
        return saved;
    }

    /** 某条 FMEA 的评分记录（首次 + 复评，按打分时间升序） */
    public List<FmScore> scores(Long fmId) {
        get(fmId);
        return fmScoreMapper.selectList(new LambdaQueryWrapper<FmScore>()
                .eq(FmScore::getFmId, fmId)
                .orderByAsc(FmScore::getScoredAt)
                .orderByAsc(FmScore::getId));
    }

    /**
     * 某设备下每条 FMEA 的评分记录数（M2-06 双人打分提示用）。
     * 一次查询取回，避免列表页逐行调用。
     */
    public Map<Long, Integer> scoreCounts(Long equipmentId) {
        List<FmRecord> records = listByEquipment(equipmentId);
        if (records.isEmpty()) {
            return Map.of();
        }
        List<Long> fmIds = records.stream().map(FmRecord::getId).toList();
        List<FmScore> scores = fmScoreMapper.selectList(new LambdaQueryWrapper<FmScore>()
                .in(FmScore::getFmId, fmIds));
        Map<Long, Integer> counts = new HashMap<>();
        for (FmScore score : scores) {
            counts.merge(score.getFmId(), 1, Integer::sum);
        }
        return counts;
    }

    @Audit(bizType = "FM", action = "DELETE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        FmRecord old = get(id);
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getFmNo());
        fmRecordMapper.deleteById(id);
    }

    // ---------------------------- 状态机动作（M2-08） ----------------------------

    /** 提交审批：DRAFT/RETURNED → PENDING；提交前跑 SAVE + SUBMIT 两阶段校验 */
    @Audit(bizType = "FM", action = "SUBMIT", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public FmRecord submit(Long id) {
        FmRecord fm = get(id);
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(fm.getStatus()), DocEvent.SUBMIT);
        validateSubmit(fm);
        AuditContext.snapshotBefore(fm);
        AuditContext.bizNo(fm.getFmNo());
        fm.setStatus(target.name());
        fmRecordMapper.updateById(fm);
        return fmRecordMapper.selectById(id);
    }

    /**
     * 一键完成（M7 简易工具）：DRAFT/RETURNED → APPROVED，跳过 PENDING 中间态。
     * 校验器与 SUBMIT 完全一致；允许编制人即完成人（无岗位分离）。
     */
    @Audit(bizType = "FM", action = "FINISH", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public FmRecord finish(Long id) {
        FmRecord fm = get(id);
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(fm.getStatus()), DocEvent.FINISH);
        validateSubmit(fm);
        AuditContext.snapshotBefore(fm);
        AuditContext.bizNo(fm.getFmNo());
        fm.setStatus(target.name());
        fm.setReviewRequired(0);
        fmRecordMapper.updateById(fm);
        return fmRecordMapper.selectById(id);
    }

    /** 批准：仅 PENDING；编制人不能批准自己编制的记录（同一人切换角色也拦截） */
    @Audit(bizType = "FM", action = "APPROVE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public FmRecord approve(Long id) {
        FmRecord fm = get(id);
        // 先判流转是否合法，再判人员：草稿直接批准应返回非法流转（400）而不是越权提示
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(fm.getStatus()), DocEvent.APPROVE);
        Long currentUserId = userFacade.currentUserId();
        if (currentUserId != null && currentUserId.equals(fm.getCreatedBy())) {
            throw new BizException("APPROVER_SAME_AS_AUTHOR", "编制人不能批准自己编制的记录");
        }
        AuditContext.snapshotBefore(fm);
        AuditContext.bizNo(fm.getFmNo());
        fm.setStatus(target.name());
        fm.setReviewRequired(0);
        fmRecordMapper.updateById(fm);
        return fmRecordMapper.selectById(id);
    }

    /** 退回：仅 PENDING；理由必填并落库 */
    @Audit(bizType = "FM", action = "REJECT", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public FmRecord reject(Long id, String reason) {
        FmRecord fm = get(id);
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(fm.getStatus()), DocEvent.REJECT);
        if (reason == null || reason.isBlank()) {
            throw new BizException("REJECT_REASON_REQUIRED", "退回必须填写理由");
        }
        AuditContext.snapshotBefore(fm);
        AuditContext.bizNo(fm.getFmNo());
        fm.setStatus(target.name());
        fm.setReturnReason(reason.trim());
        fmRecordMapper.updateById(fm);
        return fmRecordMapper.selectById(id);
    }

    /**
     * 修订（M3-01 · D1 收敛）：以已批准记录为蓝本生成一条新草稿（rev+1），
     * 旧记录保持 APPROVED 不动（02 §6.1 修订版方案）。
     * - 新草稿继承全部业务字段与判据版本，风险指标按当前阈值重算；
     * - 新编号 FM-{n}（uk_fm_no 唯一，不能复用旧号），rcm_no / return_reason 清空；
     * - 首轮与复评评分一并复制到新 fm_id，保留评分依据链；
     * - 旧记录的 REVISE 动作由审计切面留痕（bizId=旧 id，after=新草稿）。
     */
    @Audit(bizType = "FM", action = "REVISE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public FmRecord revise(Long id) {
        FmRecord old = get(id);
        // 状态机守卫：仅 APPROVED 允许 REVISE（其它状态抛非法流转）
        DocStatus target = DocStateMachine.next(DocStatus.valueOf(old.getStatus()), DocEvent.REVISE);
        AuditContext.snapshotBefore(old);

        FmRecord draft = new FmRecord();
        draft.setEquipmentId(old.getEquipmentId());
        draft.setComponentId(old.getComponentId());
        applyEditable(old, draft);
        applyReduceRate(draft);
        validateSave(draft);
        applyRisk(draft);
        draft.setStatus(target.name());
        draft.setRev(old.getRev() + 1);
        draft.setDeleted(0);
        draft.setReviewRequired(0);
        draft.setRcmNo(null);
        draft.setReturnReason(null);
        draft.setFmNo(noGenerator.next(SeqKey.FM, null));
        fmRecordMapper.insert(draft);
        AuditContext.bizNo(draft.getFmNo());

        FmRecord saved = fmRecordMapper.selectById(draft.getId());
        // 复制评分记录（首轮 + 复评），依据/判据版本/打分人原样继承
        copyScores(old.getId(), saved.getId());
        AuditContext.snapshotAfter(saved);
        return saved;
    }

    /** 修订时把旧记录的评分行复制到新草稿（保留打分人与依据链） */
    private void copyScores(Long fromFmId, Long toFmId) {
        List<FmScore> oldScores = fmScoreMapper.selectList(new LambdaQueryWrapper<FmScore>()
                .eq(FmScore::getFmId, fromFmId)
                .orderByAsc(FmScore::getScoreRound));
        for (FmScore src : oldScores) {
            FmScore copy = new FmScore();
            copy.setFmId(toFmId);
            copy.setScoreRound(src.getScoreRound());
            copy.setScorerId(src.getScorerId());
            copy.setS(src.getS());
            copy.setO(src.getO());
            copy.setD(src.getD());
            copy.setBasis(src.getBasis());
            copy.setCriteriaVersion(src.getCriteriaVersion());
            copy.setDiscussion(src.getDiscussion());
            copy.setScoredAt(src.getScoredAt());
            copy.setRev(0);
            copy.setDeleted(0);
            fmScoreMapper.insert(copy);
        }
    }

    // ------------------------------------------------------------------

    /** 业务字段整体复制；生成列与系统计算列不在此列 */
    private void applyEditable(FmRecord in, FmRecord target) {
        target.setFunctionDesc(in.getFunctionDesc());
        target.setPerfStd(in.getPerfStd());
        target.setFunctionFailure(in.getFunctionFailure());
        target.setFailureMode(in.getFailureMode());
        target.setFailureCause(in.getFailureCause());
        target.setLocalEffect(in.getLocalEffect());
        target.setFinalEffect(in.getFinalEffect());
        target.setSevereConsequence(in.getSevereConsequence() == null ? "N" : in.getSevereConsequence());
        target.setPrevention(in.getPrevention());
        target.setDetection(in.getDetection());
        target.setS(in.getS());
        target.setO(in.getO());
        target.setD(in.getD());
        target.setScoreBasis(in.getScoreBasis());
        target.setOEvidence(in.getOEvidence());
        target.setMeasure(in.getMeasure());
        target.setMeasureTarget(in.getMeasureTarget());
        target.setTargetScore(in.getTargetScore());
        target.setDeptId(in.getDeptId());
        target.setPlanDate(in.getPlanDate());
        target.setRetestS(in.getRetestS());
        target.setRetestO(in.getRetestO());
        target.setRetestD(in.getRetestD());
        target.setMeasureVerifiedDate(in.getMeasureVerifiedDate());
        target.setConclusion(in.getConclusion());
        target.setCriteriaVersion(in.getCriteriaVersion());
    }

    /**
     * 判据版本以服务端当前启用版本为准（M2-06）：前端传值一律忽略。
     * 分值为空时清空，避免残留历史判据版本。
     */
    private void applyCriteriaVersion(FmRecord fm) {
        if (fm.getS() != null && fm.getO() != null && fm.getD() != null) {
            fm.setCriteriaVersion(sodService.activeVersion().getVersion());
        } else {
            fm.setCriteriaVersion(null);
        }
    }

    /**
     * 风险降低率 = 1 − 复评RPN ÷ RPN（BR-6.1.5），保留 4 位小数；
     * 复评 S/O/D 未填齐时清空，避免残留上次结果。
     */
    private void applyReduceRate(FmRecord fm) {
        if (fm.getS() == null || fm.getO() == null || fm.getD() == null
                || fm.getRetestS() == null || fm.getRetestO() == null || fm.getRetestD() == null) {
            fm.setReduceRate(null);
            return;
        }
        long rpn = (long) fm.getS() * fm.getO() * fm.getD();
        long retestRpn = (long) fm.getRetestS() * fm.getRetestO() * fm.getRetestD();
        fm.setReduceRate(BigDecimal.valueOf(rpn - retestRpn)
                .divide(BigDecimal.valueOf(rpn), 4, RoundingMode.HALF_UP));
    }

    /**
     * 写一条评分记录：round 1 首次打分、round 2 复评。
     * 依据优先取评分依据；复评时补上措施验证日期，保证第 2 轮可追溯。
     */
    private void recordScore(FmRecord fm, int round, Integer s, Integer o, Integer d) {
        if (s == null || o == null || d == null) {
            return;
        }
        FmScore score = new FmScore();
        score.setFmId(fm.getId());
        score.setScoreRound(round);
        Long userId = userFacade.currentUserId();
        score.setScorerId(userId == null ? 0L : userId);
        score.setS(s);
        score.setO(o);
        score.setD(d);
        score.setBasis(scoreBasisFor(fm, round));
        String version = fm.getCriteriaVersion();
        if (version == null || version.isBlank()) {
            version = sodService.activeVersion().getVersion();
        }
        score.setCriteriaVersion(version);
        score.setScoredAt(LocalDateTime.now());
        score.setRev(0);
        score.setDeleted(0);
        fmScoreMapper.insert(score);
    }

    private String scoreBasisFor(FmRecord fm, int round) {
        String base = fm.getScoreBasis() == null ? "" : fm.getScoreBasis().trim();
        if (round == 2 && fm.getMeasureVerifiedDate() != null) {
            String prefix = "复评依据：措施验证 " + fm.getMeasureVerifiedDate();
            return base.isEmpty() ? prefix : prefix + "；" + base;
        }
        return base.isEmpty() ? "（未填写评分依据）" : base;
    }

    /**
     * 保存阶段校验：一次性执行全部 SAVE 校验器；
     * BLOCK 项收集后整体抛出（前端能看到全部问题），AUTO_FIX 项已在实体上就地修正。
     */
    private void validateSave(FmRecord fm) {
        ValidationResult result = validatorRegistry.validate(ValidatorGroup.SAVE, fm, contextFor(fm));
        if (result.blocked()) {
            throw new ValidationException(result.violations());
        }
    }

    /**
     * 提交阶段校验（M2-08）：SUBMIT = SAVE + 提交专用项（03 文档 5.5）。
     * 两阶段违规项合并后一次性返回，避免用户改完保存项又被提交项拦下。
     */
    private void validateSubmit(FmRecord fm) {
        FmeaValidationContext ctx = contextFor(fm);
        List<Violation> violations = new ArrayList<>();
        violations.addAll(validatorRegistry.validate(ValidatorGroup.SAVE, fm, ctx).violations());
        violations.addAll(validatorRegistry.validate(ValidatorGroup.SUBMIT, fm, ctx).violations());
        ValidationResult result = new ValidationResult(violations);
        if (result.blocked()) {
            throw new ValidationException(result.violations());
        }
    }

    private FmeaValidationContext contextFor(FmRecord fm) {
        Equipment eq = equipmentMapper.selectById(fm.getEquipmentId());
        return new FmeaValidationContext(
                eq == null ? null : eq.getCommissionDate(),
                paramFacade.intValue("new_equipment.months"),
                LocalDate.now());
    }

    /** 业务字段是否发生变化（用于 APPROVED 记录的"待复核"标记） */
    private boolean businessChanged(FmRecord a, FmRecord b) {
        return !Objects.equals(a.getFunctionDesc(), b.getFunctionDesc())
                || !Objects.equals(a.getPerfStd(), b.getPerfStd())
                || !Objects.equals(a.getFunctionFailure(), b.getFunctionFailure())
                || !Objects.equals(a.getFailureMode(), b.getFailureMode())
                || !Objects.equals(a.getFailureCause(), b.getFailureCause())
                || !Objects.equals(a.getLocalEffect(), b.getLocalEffect())
                || !Objects.equals(a.getFinalEffect(), b.getFinalEffect())
                || !Objects.equals(a.getSevereConsequence(), b.getSevereConsequence())
                || !Objects.equals(a.getPrevention(), b.getPrevention())
                || !Objects.equals(a.getDetection(), b.getDetection())
                || !Objects.equals(a.getS(), b.getS())
                || !Objects.equals(a.getO(), b.getO())
                || !Objects.equals(a.getD(), b.getD())
                || !Objects.equals(a.getScoreBasis(), b.getScoreBasis())
                || !Objects.equals(a.getOEvidence(), b.getOEvidence())
                || !Objects.equals(a.getMeasure(), b.getMeasure())
                || !Objects.equals(a.getMeasureTarget(), b.getMeasureTarget())
                || !Objects.equals(a.getTargetScore(), b.getTargetScore())
                || !Objects.equals(a.getDeptId(), b.getDeptId())
                || !Objects.equals(a.getPlanDate(), b.getPlanDate())
                || !Objects.equals(a.getRetestS(), b.getRetestS())
                || !Objects.equals(a.getRetestO(), b.getRetestO())
                || !Objects.equals(a.getRetestD(), b.getRetestD())
                || !Objects.equals(a.getMeasureVerifiedDate(), b.getMeasureVerifiedDate())
                || !Objects.equals(a.getConclusion(), b.getConclusion());
    }

    /**
     * 按当前工厂阈值计算并回填 risk_level / need_rcm / action_priority / high_severity。
     * 分值为空时四项一并清空（high_severity 归 0），避免残留旧风险结论。
     */
    /** 导入通道兜底：编号保留时校验厂内唯一（预检已查，此处防并发/脏数据） */
    private String assertFmNoUnique(String fmNo) {
        Long dup = fmRecordMapper.selectCount(new LambdaQueryWrapper<FmRecord>()
                .eq(FmRecord::getFmNo, fmNo));
        if (dup != null && dup > 0) {
            throw new BizException("FM_NO_DUPLICATE", "FMEA 编号已存在：" + fmNo);
        }
        return fmNo;
    }

    private void applyRisk(FmRecord fm) {
        RiskResult r = RiskCalculator.evaluate(fm.getS(), fm.getO(), fm.getD(),
                "Y".equals(fm.getSevereConsequence()), riskThresholdProvider.current());
        if (r == null) {
            fm.setRiskLevel(null);
            fm.setNeedRcm(null);
            fm.setActionPriority(null);
            fm.setHighSeverity(0);
            return;
        }
        fm.setRiskLevel(r.riskLevel());
        fm.setNeedRcm(r.needRcm());
        fm.setActionPriority(r.actionPriority());
        fm.setHighSeverity(r.highSeverity());
    }

    private void requireBasics(FmRecord in) {
        String[] labels = {"设备功能", "性能标准", "功能失效", "失效模式", "失效原因",
                "局部影响", "最终影响", "现有预防措施", "现有探测措施"};
        String[] values = {in.getFunctionDesc(), in.getPerfStd(), in.getFunctionFailure(),
                in.getFailureMode(), in.getFailureCause(), in.getLocalEffect(),
                in.getFinalEffect(), in.getPrevention(), in.getDetection()};
        for (int i = 0; i < labels.length; i++) {
            if (values[i] == null || values[i].isBlank()) {
                throw new BizException("FM_FIELD_REQUIRED", labels[i] + "不能为空");
            }
        }
    }
}
