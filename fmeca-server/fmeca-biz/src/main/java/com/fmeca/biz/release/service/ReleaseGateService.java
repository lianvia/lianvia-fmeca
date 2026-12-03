package com.fmeca.biz.release.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.mapper.FmRecordMapper;
import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.biz.analysis.rcm.mapper.RcmDecisionMapper;
import com.fmeca.biz.analysis.rcm.mapper.RcmStrategyMapper;
import com.fmeca.biz.release.entity.WfApproval;
import com.fmeca.biz.release.entity.WfCheckItem;
import com.fmeca.biz.release.entity.WfIssue;
import com.fmeca.biz.release.entity.WfReleaseBatch;
import com.fmeca.biz.release.mapper.WfApprovalMapper;
import com.fmeca.biz.release.mapper.WfCheckItemMapper;
import com.fmeca.biz.release.mapper.WfIssueMapper;
import com.fmeca.biz.standard.entity.StdDoc;
import com.fmeca.biz.standard.entity.StdLube;
import com.fmeca.biz.standard.entity.StdPm;
import com.fmeca.biz.standard.entity.StdSopStep;
import com.fmeca.biz.standard.mapper.StdDocMapper;
import com.fmeca.biz.standard.mapper.StdLubeMapper;
import com.fmeca.biz.standard.mapper.StdPmMapper;
import com.fmeca.biz.standard.mapper.StdSopStepMapper;
import com.fmeca.framework.validation.Violation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 发布门禁（02 §8.5）：G01~G09 一次性返回全部违规项。
 * 与 M4-02/03 的保存/提交校验分层，此处只做发布前的最终自动校验。
 */
@Service
@RequiredArgsConstructor
public class ReleaseGateService {

    private static final Set<String> SIGNED = Set.of("PASS", "PASS_COND", "NA");
    private static final List<String> DISCIPLINES =
            List.of("EQUIP", "MAINTAIN", "PRODUCTION", "PROCESS", "QUALITY", "SAFETY", "FINAL");

    private final FmRecordMapper fmMapper;
    private final RcmDecisionMapper rcmMapper;
    private final RcmStrategyMapper strategyMapper;
    private final StdLubeMapper lubeMapper;
    private final StdDocMapper docMapper;
    private final StdPmMapper pmMapper;
    private final StdSopStepMapper sopStepMapper;
    private final WfCheckItemMapper checkMapper;
    private final WfApprovalMapper approvalMapper;
    private final WfIssueMapper issueMapper;

    public List<Violation> check(WfReleaseBatch batch) {
        List<Violation> v = new ArrayList<>();
        Map<String, Object> stats = stats();
        long fmea = num(stats.get("fmeaCount"));
        long needRcm = num(stats.get("needRcmCount"));
        long rcm = num(stats.get("rcmCount"));
        long approvedRcm = num(stats.get("approvedRcmCount"));

        // 1 统计达标
        if (fmea == 0) v.add(block("G01", "FMEA 记录为空"));
        if (rcm < needRcm) v.add(block("G02", "RCM 记录数少于需 RCM 数（" + rcm + "/" + needRcm + "）"));
        if (approvedRcm < rcm) v.add(block("G03", "存在未批准的 RCM（" + approvedRcm + "/" + rcm + "）"));

        // 2 策略与周期
        if (num(stats.get("strategyCount")) == 0) {
            v.add(block("G04", "策略记录为空"));
        } else if (strategyMapper.selectCount(new LambdaQueryWrapper<RcmStrategy>()
                .isNull(RcmStrategy::getCycleBasis)
                .or().eq(RcmStrategy::getCycleBasis, "")) > 0) {
            v.add(block("G04", "存在缺少周期依据的策略"));
        }

        // 3 润滑
        if (num(stats.get("lubePendingCount")) > 0) {
            v.add(block("G05", "润滑存在待补/待确认项"));
        }

        // 4 SOP
        if (pmMapper.selectCount(new LambdaQueryWrapper<StdPm>()
                .eq(StdPm::getIsCurrent, 1)
                .eq(StdPm::getNeedSop, "Y")
                .and(w -> w.isNull(StdPm::getSopDocNo).or().eq(StdPm::getSopDocNo, ""))) > 0) {
            v.add(block("G06", "存在需要 SOP 但未关联的保养任务"));
        }

        // 5 闭环检查
        long badChecks = checkMapper.selectCount(new LambdaQueryWrapper<WfCheckItem>()
                .eq(WfCheckItem::getBatchId, batch.getId())
                .and(w -> w.eq(WfCheckItem::getResult, "TBC").or().eq(WfCheckItem::getResult, "FAIL")));
        if (badChecks > 0) v.add(block("G07", "闭环检查存在 " + badChecks + " 项待检查/不通过"));

        // 6 会签：6 专业位可为 PASS/PASS_COND/NA；FINAL 必须 PASS
        List<WfApproval> approvals = approvalMapper.selectList(new LambdaQueryWrapper<WfApproval>()
                .eq(WfApproval::getBatchId, batch.getId()));
        for (String discipline : DISCIPLINES) {
            if (approvals.stream().noneMatch(a -> discipline.equals(a.getDiscipline()))) {
                v.add(block("G08P", "缺少会签位：" + discipline));
                continue;
            }
        }
        for (WfApproval a : approvals) {
            String result = a.getResult();
            if (!SIGNED.contains(result)) {
                v.add(block("G08", "会签未完成：" + a.getDiscipline()));
            }
            if ("PASS_COND".equals(result) && (a.getOpinion() == null || a.getOpinion().isBlank())) {
                v.add(block("G08C", "有条件通过未写明条件：" + a.getDiscipline()));
            }
        }
        WfApproval finalApproval = approvals.stream()
                .filter(a -> "FINAL".equals(a.getDiscipline())).findFirst().orElse(null);
        if (finalApproval == null || !"PASS".equals(finalApproval.getResult())
                || finalApproval.getApproverId() == null) {
            v.add(block("G08F", "最终批准位未通过或未指定批准人"));
        } else if (finalApproval.getApproverId().equals(batch.getCreatedBy())) {
            v.add(block("G08F", "编制人不得作为最终批准人"));
        }

        // 7 问题台账
        long openIssues = issueMapper.selectCount(new LambdaQueryWrapper<WfIssue>()
                .in(WfIssue::getStatus, List.of("OPEN", "FIXING")));
        if (openIssues > 0) v.add(block("G09", "存在未关闭且未正式接受风险的问题（" + openIssues + "）"));
        long badRisk = issueMapper.selectCount(new LambdaQueryWrapper<WfIssue>()
                .eq(WfIssue::getStatus, "RISK_ACCEPTED")
                .and(w -> w.isNull(WfIssue::getAcceptedBy).or().isNull(WfIssue::getReviewDate)));
        if (badRisk > 0) v.add(block("G09R", "接受风险缺少批准人或复审日期"));
        return v;
    }

    /** FR-8.1：12 项自动统计，随数据实时刷新 */
    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("fmeaCount", fmMapper.selectCount(null));
        m.put("needRcmCount", fmMapper.selectCount(new LambdaQueryWrapper<FmRecord>().eq(FmRecord::getNeedRcm, "Y")));
        m.put("rcmCount", rcmMapper.selectCount(null));
        m.put("approvedRcmCount", rcmMapper.selectCount(new LambdaQueryWrapper<RcmDecision>().eq(RcmDecision::getStatus, "APPROVED")));
        m.put("strategyCount", strategyMapper.selectCount(null));
        m.put("inspectCount", docMapper.selectCount(new LambdaQueryWrapper<StdDoc>()
                .eq(StdDoc::getDocType, "INSPECT").ne(StdDoc::getStatus, "OBSOLETE")));
        m.put("patrolCount", docMapper.selectCount(new LambdaQueryWrapper<StdDoc>()
                .eq(StdDoc::getDocType, "PATROL").ne(StdDoc::getStatus, "OBSOLETE")));
        m.put("lubeCount", docMapper.selectCount(new LambdaQueryWrapper<StdDoc>()
                .eq(StdDoc::getDocType, "LUBE").ne(StdDoc::getStatus, "OBSOLETE")));
        m.put("pmCount", docMapper.selectCount(new LambdaQueryWrapper<StdDoc>()
                .eq(StdDoc::getDocType, "PM").ne(StdDoc::getStatus, "OBSOLETE")));
        m.put("lubePendingCount", lubeMapper.selectCount(new LambdaQueryWrapper<StdLube>()
                .eq(StdLube::getIsCurrent, 1)
                .and(w -> w.isNull(StdLube::getCompleteness).or().ne(StdLube::getCompleteness, "COMPLETE"))));
        m.put("sopStepCount", sopStepMapper.selectCount(null));
        m.put("trialCount", 0L); // tr_trial 属 M6，未建表
        return m;
    }

    private long num(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    private Violation block(String code, String message) {
        return Violation.block(code, null, message);
    }
}
