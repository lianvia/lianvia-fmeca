package com.fmeca.admin.loop;

import com.fmeca.biz.loop.entity.TrTrial;
import com.fmeca.biz.loop.service.LoopTrialService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 试运行与数据闭环（M6-01，FR-9）。
 *
 * - 记录：CRUD（编号 TR-xxx，21 列语义）；
 * - 统计：GET /loop/trial/stats?stNo=（发现率/误报率/漏报率，FR-9.2）；
 * - 待办：GET /loop/trial/due?days=7（复审到期未回写，FR-9.5）。
 */
@RestController
@RequestMapping("/loop/trial")
@RequiredArgsConstructor
public class LoopTrialController {

    private final LoopTrialService trialService;

    @GetMapping("/list")
    public Result<List<TrTrial>> list(@RequestParam(required = false) Long equipmentId,
                                      @RequestParam(required = false) String stNo,
                                      @RequestParam(required = false) String recordType) {
        return Result.ok(trialService.list(equipmentId, stNo, recordType));
    }

    @GetMapping("/{id}")
    public Result<TrTrial> get(@PathVariable Long id) {
        return Result.ok(trialService.get(id));
    }

    @PostMapping
    public Result<TrTrial> create(@RequestBody TrTrial input) {
        return Result.ok(trialService.create(input));
    }

    @PutMapping("/{id}")
    public Result<TrTrial> update(@PathVariable Long id, @RequestBody TrTrial input) {
        return Result.ok(trialService.update(id, input));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        trialService.delete(id);
        return Result.ok(null);
    }

    /** 按策略/任务聚合命中率（FR-9.2） */
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats(@RequestParam String stNo) {
        return Result.ok(trialService.stats(stNo));
    }

    /** 复审到期待办（FR-9.5） */
    @GetMapping("/due")
    public Result<List<TrTrial>> due(@RequestParam(defaultValue = "7") int days) {
        return Result.ok(trialService.due(days));
    }
}
