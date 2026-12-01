package com.fmeca.admin.fm;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.entity.FmScore;
import com.fmeca.biz.analysis.fm.service.FmRecordService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 功能与 FMEA（M2-01）：模型与基础 CRUD。
 * 编号 FM-{3位} 由后端生成；rpn / retest_rpn 为数据库生成列，只读。
 * 风险计算、校验器、状态机分别在 M2-02 / M2-03 / M2-08 接入。
 */
@RestController
@RequestMapping("/fm/records")
@RequiredArgsConstructor
public class FmRecordController {

    private final FmRecordService fmRecordService;

    @GetMapping("/page")
    public Result<Page<FmRecord>> page(@RequestParam(defaultValue = "1") long current,
                                       @RequestParam(defaultValue = "20") long size,
                                       @RequestParam(required = false) Long equipmentId,
                                       @RequestParam(required = false) Long componentId,
                                       @RequestParam(required = false) String status,
                                       @RequestParam(required = false) String keyword) {
        return Result.ok(fmRecordService.page(current, size, equipmentId, componentId, status, keyword));
    }

    /** 某设备全部 FMEA（宽表页按设备加载） */
    @GetMapping("/by-equipment/{equipmentId}")
    public Result<List<FmRecord>> byEquipment(@PathVariable Long equipmentId) {
        return Result.ok(fmRecordService.listByEquipment(equipmentId));
    }

    @GetMapping("/{id}")
    public Result<FmRecord> get(@PathVariable Long id) {
        return Result.ok(fmRecordService.get(id));
    }

    /** 评分记录（M2-06）：评分人、打分时间、依据、判据版本 */
    @GetMapping("/{id}/scores")
    public Result<List<FmScore>> scores(@PathVariable Long id) {
        return Result.ok(fmRecordService.scores(id));
    }

    /** 某设备下每条 FMEA 的评分记录数，用于"建议第二人独立打分"提示 */
    @GetMapping("/by-equipment/{equipmentId}/score-counts")
    public Result<Map<Long, Integer>> scoreCounts(@PathVariable Long equipmentId) {
        return Result.ok(fmRecordService.scoreCounts(equipmentId));
    }

    @PostMapping
    public Result<FmRecord> create(@RequestBody FmRecord body) {
        return Result.ok(fmRecordService.create(body));
    }

    @PutMapping("/{id}")
    public Result<FmRecord> update(@PathVariable Long id, @RequestBody FmRecord body) {
        return Result.ok(fmRecordService.update(id, body));
    }

    /** 提交审批（M2-08）：DRAFT/RETURNED → PENDING */
    @PostMapping("/{id}/submit")
    public Result<FmRecord> submit(@PathVariable Long id) {
        return Result.ok(fmRecordService.submit(id));
    }

    /** 批准：PENDING → APPROVED，编制人不能批准自己编制的记录 */
    @PostMapping("/{id}/approve")
    public Result<FmRecord> approve(@PathVariable Long id) {
        return Result.ok(fmRecordService.approve(id));
    }

    /** 退回：PENDING → RETURNED，body {"reason":"..."} */
    @PostMapping("/{id}/reject")
    public Result<FmRecord> reject(@PathVariable Long id,
                                   @RequestBody(required = false) Map<String, String> body) {
        return Result.ok(fmRecordService.reject(id, body == null ? null : body.get("reason")));
    }

    /** 修订：APPROVED → DRAFT（rev+1） */
    @PostMapping("/{id}/revise")
    public Result<FmRecord> revise(@PathVariable Long id) {
        return Result.ok(fmRecordService.revise(id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        fmRecordService.delete(id);
        return Result.ok();
    }
}
