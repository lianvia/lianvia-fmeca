package com.fmeca.admin.rcm;

import com.fmeca.biz.analysis.rcm.entity.RcmDecision;
import com.fmeca.biz.analysis.rcm.entity.RcmStrategy;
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
}
