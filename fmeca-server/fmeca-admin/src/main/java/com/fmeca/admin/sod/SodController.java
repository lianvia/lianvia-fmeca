package com.fmeca.admin.sod;

import com.fmeca.biz.analysis.sod.entity.SodCriteria;
import com.fmeca.biz.analysis.sod.entity.SodRule;
import com.fmeca.biz.analysis.sod.entity.SodVersion;
import com.fmeca.biz.analysis.sod.service.SodService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * SOD 判据库（M1-05）：只读查阅 + 版本切换。
 * 判据文本为企标依据，系统内不提供编辑接口。
 */
@RestController
@RequestMapping("/sod")
@RequiredArgsConstructor
public class SodController {

    private final SodService sodService;

    @GetMapping("/versions")
    public Result<List<SodVersion>> versions() {
        return Result.ok(sodService.versions());
    }

    @GetMapping("/versions/active")
    public Result<SodVersion> activeVersion() {
        return Result.ok(sodService.activeVersion());
    }

    /** 切换启用版本 */
    @PutMapping("/versions/{versionId}/activate")
    public Result<SodVersion> activate(@PathVariable Long versionId) {
        return Result.ok(sodService.activate(versionId));
    }

    /** 判据列表：按类型（S/O/D）与分值（1~10）筛选，默认当前启用版本 */
    @GetMapping("/criteria")
    public Result<List<SodCriteria>> criteria(@RequestParam(required = false) Long versionId,
                                              @RequestParam(required = false) String kind,
                                              @RequestParam(required = false) Integer score) {
        return Result.ok(sodService.criteria(versionId, kind, score));
    }

    /** 类型 + 分值直达某一条 */
    @GetMapping("/criteria/at")
    public Result<SodCriteria> criteriaAt(@RequestParam(required = false) Long versionId,
                                          @RequestParam String kind,
                                          @RequestParam Integer score) {
        return Result.ok(sodService.criteriaAt(versionId, kind, score));
    }

    /** 打分纪律 R1~R14 */
    @GetMapping("/rules")
    public Result<List<SodRule>> rules(@RequestParam(required = false) Long versionId) {
        return Result.ok(sodService.rules(versionId));
    }
}
