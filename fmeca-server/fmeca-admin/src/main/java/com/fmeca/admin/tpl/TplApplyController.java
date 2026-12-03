package com.fmeca.admin.tpl;

import com.fmeca.biz.support.tpl.entity.TplApplyLog;
import com.fmeca.biz.support.tpl.service.TplApplyService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 模板套用向导（M6-03，FR-15.4~15.6）。
 *
 * - 预览：POST /tpl/apply/preview（条目统计 + 占位符命中，不落库）；
 * - 套用：POST /tpl/apply（一个事务生成全 DRAFT 草稿 + tpl_apply_log 留痕）；
 * - 记录：GET /tpl/apply/logs?equipmentId=；确认/放弃：POST /tpl/apply/logs/{id}/settle。
 */
@RestController
@RequestMapping("/tpl/apply")
@RequiredArgsConstructor
public class TplApplyController {

    private final TplApplyService applyService;

    /** 套用预览：vars 为用户补充占位符变量表（可空） */
    @PostMapping("/preview")
    public Result<Map<String, Object>> preview(@RequestBody Map<String, Object> body) {
        Long packageId = ((Number) body.get("packageId")).longValue();
        Long equipmentId = body.get("equipmentId") == null ? null : ((Number) body.get("equipmentId")).longValue();
        Long componentId = body.get("componentId") == null ? null : ((Number) body.get("componentId")).longValue();
        @SuppressWarnings("unchecked")
        Map<String, String> vars = (Map<String, String>) body.get("vars");
        return Result.ok(applyService.preview(packageId, equipmentId, componentId, vars));
    }

    /** 套用：生成全 DRAFT 草稿（FMEA 评分依据为待复核标记，提交前必须人工替换） */
    @PostMapping
    public Result<Map<String, Object>> apply(@RequestBody Map<String, Object> body) {
        Long packageId = ((Number) body.get("packageId")).longValue();
        Long equipmentId = ((Number) body.get("equipmentId")).longValue();
        Long componentId = body.get("componentId") == null ? null : ((Number) body.get("componentId")).longValue();
        @SuppressWarnings("unchecked")
        Map<String, String> vars = (Map<String, String>) body.get("vars");
        return Result.ok(applyService.apply(packageId, equipmentId, componentId, vars));
    }

    @GetMapping("/logs")
    public Result<List<TplApplyLog>> logs(@RequestParam(required = false) Long equipmentId) {
        return Result.ok(applyService.logs(equipmentId));
    }

    /** action=CONFIRMED / ABANDONED */
    @PostMapping("/logs/{id}/settle")
    public Result<TplApplyLog> settle(@PathVariable Long id, @RequestParam String action) {
        return Result.ok(applyService.settle(id, action));
    }
}
