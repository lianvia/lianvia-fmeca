package com.fmeca.admin.std;

import com.fmeca.biz.standard.entity.StdSop;
import com.fmeca.biz.standard.entity.StdSopStep;
import com.fmeca.biz.standard.service.StdSopService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** SOP 与步骤（M4-03） */
@RestController
@RequestMapping("/std/sop")
@RequiredArgsConstructor
public class StdSopController {

    private final StdSopService sopService;

    @GetMapping
    public Result<List<StdSop>> list(@RequestParam(required = false) Long equipmentId,
                                     @RequestParam(required = false) String status) {
        return Result.ok(sopService.list(equipmentId, status));
    }

    @GetMapping("/{id}")
    public Result<StdSop> get(@PathVariable Long id) {
        return Result.ok(sopService.get(id));
    }

    @GetMapping("/{id}/steps")
    public Result<List<StdSopStep>> steps(@PathVariable Long id) {
        return Result.ok(sopService.steps(id));
    }

    @PostMapping("/from-pm/{pmId}")
    public Result<StdSop> createFromPm(@PathVariable Long pmId) {
        return Result.ok(sopService.createFromPm(pmId));
    }

    @PostMapping("/{id}/steps")
    public Result<StdSopStep> addStep(@PathVariable Long id,
                                      @RequestParam(required = false) Integer atStepNo,
                                      @RequestBody StdSopStep body) {
        return Result.ok(sopService.addStep(id, body, atStepNo));
    }

    @PutMapping("/{id}/steps/{stepNo}")
    public Result<StdSopStep> updateStep(@PathVariable Long id, @PathVariable Integer stepNo,
                                         @RequestBody StdSopStep body) {
        return Result.ok(sopService.updateStep(id, stepNo, body));
    }

    @DeleteMapping("/{id}/steps/{stepNo}")
    public Result<Void> deleteStep(@PathVariable Long id, @PathVariable Integer stepNo) {
        sopService.deleteStep(id, stepNo);
        return Result.ok(null);
    }

    /** 一键完成（M7）：草稿 → 已发布，跳过 PENDING */
    @PostMapping("/{id}/finish")
    public Result<StdSop> finish(@PathVariable Long id) {
        return Result.ok(sopService.finish(id));
    }

    @PostMapping("/{id}/submit")
    public Result<StdSop> submit(@PathVariable Long id) {
        return Result.ok(sopService.submit(id));
    }

    @PostMapping("/{id}/reject")
    public Result<StdSop> reject(@PathVariable Long id, @RequestParam String reason) {
        return Result.ok(sopService.reject(id, reason));
    }
}
