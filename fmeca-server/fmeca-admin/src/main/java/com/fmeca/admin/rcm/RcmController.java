package com.fmeca.admin.rcm;

import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
import com.fmeca.biz.analysis.rcm.entity.RcmTraceView;
import com.fmeca.biz.analysis.rcm.service.RcmDecisionService;
import com.fmeca.biz.analysis.rcm.service.RcmStrategyService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * RCM 决策与策略（M3-02 骨架接口）。
 * 7 步向导 / 校验器 / 反查在 M3-03~M3-05 扩充。
 */
@RestController
@RequestMapping("/rcm")
@RequiredArgsConstructor
public class RcmController {

    private final RcmDecisionService rcmDecisionService;
    private final RcmStrategyService rcmStrategyService;

    @GetMapping("/decisions")
    public Result<List<RcmDecision>> decisions(@RequestParam(required = false) Long equipmentId,
                                               @RequestParam(required = false) String status) {
        return Result.ok(rcmDecisionService.list(equipmentId, status));
    }

    @GetMapping("/decisions/{id}")
    public Result<RcmDecision> decision(@PathVariable Long id) {
        return Result.ok(rcmDecisionService.get(id));
    }

    /** 从 FMEA 转 RCM：一条失效模式一条决策 */
    @PostMapping("/decisions/from-fm/{fmId}")
    public Result<RcmDecision> createFromFm(@PathVariable Long fmId,
                                            @RequestBody(required = false) RcmDecision body) {
        return Result.ok(rcmDecisionService.createFromFm(fmId, body));
    }

    /** 7 步向导分步保存（step=1~7） */
    @PutMapping("/decisions/{id}/step/{step}")
    public Result<RcmDecision> saveStep(@PathVariable Long id, @PathVariable int step,
                                        @RequestBody RcmDecision body) {
        return Result.ok(rcmDecisionService.saveStep(id, step, body));
    }

    /** 提交评审（触发校验器；失败返回 VALIDATION_FAILED + 违规项） */
    @PostMapping("/decisions/{id}/submit")
    public Result<RcmDecision> submit(@PathVariable Long id) {
        return Result.ok(rcmDecisionService.submit(id));
    }

    /** 一键完成（跳过 PENDING，仍跑全部校验） */
    @PostMapping("/decisions/{id}/finish")
    public Result<RcmDecision> finish(@PathVariable Long id) {
        return Result.ok(rcmDecisionService.finish(id));
    }

    /** 批准 */
    @PostMapping("/decisions/{id}/approve")
    public Result<RcmDecision> approve(@PathVariable Long id) {
        return Result.ok(rcmDecisionService.approve(id));
    }

    /** 退回（理由必填） */
    @PostMapping("/decisions/{id}/reject")
    public Result<RcmDecision> reject(@PathVariable Long id, @RequestParam String reason) {
        return Result.ok(rcmDecisionService.reject(id, reason));
    }

    /** 反查：来源 FMEA 摘要 + 下游策略/任务计数 */
    @GetMapping("/decisions/{id}/trace")
    public Result<RcmTraceView> trace(@PathVariable Long id) {
        return Result.ok(rcmDecisionService.trace(id));
    }

    @GetMapping("/strategies")
    public Result<List<RcmStrategy>> strategies(@RequestParam(required = false) Long rcmId,
                                                @RequestParam(required = false) String status) {
        return Result.ok(rcmStrategyService.list(rcmId, status));
    }

    @GetMapping("/strategies/{id}")
    public Result<RcmStrategy> strategy(@PathVariable Long id) {
        return Result.ok(rcmStrategyService.get(id));
    }

    /** 从 RCM 派生策略 */
    @PostMapping("/strategies/from-rcm/{rcmId}")
    public Result<RcmStrategy> createFromRcm(@PathVariable Long rcmId,
                                             @RequestBody(required = false) RcmStrategy body) {
        return Result.ok(rcmStrategyService.createFromRcm(rcmId, body));
    }

    /** 编辑策略（SAVE 校验：计量来源/依据必填） */
    @PutMapping("/strategies/{id}")
    public Result<RcmStrategy> updateStrategy(@PathVariable Long id, @RequestBody RcmStrategy body) {
        return Result.ok(rcmStrategyService.update(id, body));
    }

    /** 周期调整（理由必填，写 strategy_cycle_hist 留痕） */
    @PostMapping("/strategies/{id}/cycle")
    public Result<RcmStrategy> adjustCycle(@PathVariable Long id,
                                           @RequestParam java.math.BigDecimal newCycle,
                                           @RequestParam String reason,
                                           @RequestParam(required = false, defaultValue = "MANUAL") String source) {
        return Result.ok(rcmStrategyService.adjustCycle(id, newCycle, reason, source));
    }

    /** 周期变更历史 */
    @GetMapping("/strategies/{id}/cycle-history")
    public Result<List<com.fmeca.biz.analysis.rcm.entity.StrategyCycleHist>> cycleHistory(@PathVariable Long id) {
        return Result.ok(rcmStrategyService.cycleHistory(id));
    }

    /** 提交评审（预警窗口=N 或依据弱会被拦） */
    @PostMapping("/strategies/{id}/submit")
    public Result<RcmStrategy> submitStrategy(@PathVariable Long id) {
        return Result.ok(rcmStrategyService.submit(id));
    }

    /** 一键完成策略（跳过 PENDING，仍跑全部校验） */
    @PostMapping("/strategies/{id}/finish")
    public Result<RcmStrategy> finishStrategy(@PathVariable Long id) {
        return Result.ok(rcmStrategyService.finish(id));
    }

    /** 批准策略 */
    @PostMapping("/strategies/{id}/approve")
    public Result<RcmStrategy> approveStrategy(@PathVariable Long id) {
        return Result.ok(rcmStrategyService.approve(id));
    }

    /** 退回策略（理由必填） */
    @PostMapping("/strategies/{id}/reject")
    public Result<RcmStrategy> rejectStrategy(@PathVariable Long id, @RequestParam String reason) {
        return Result.ok(rcmStrategyService.reject(id, reason));
    }
}
