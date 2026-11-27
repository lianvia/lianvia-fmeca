package com.fmeca.admin.md;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.service.QualityService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 基础数据质量（M1-08）：只统计不阻断。
 * 列表项均带设备 id，前端可跳转 /md/equipment/{id} 定位问题数据。
 */
@RestController
@RequestMapping("/md/quality")
@RequiredArgsConstructor
public class QualityController {

    private final QualityService qualityService;

    /** 首页“数据质量”小组件统计 */
    @GetMapping("/summary")
    public Result<QualityService.QualitySummary> summary() {
        return Result.ok(qualityService.summary());
    }

    /** 设备缺性能标准 */
    @GetMapping("/equipment/missing-perf-std")
    public Result<Page<Equipment>> missingPerfStd(@RequestParam(defaultValue = "1") long current,
                                                  @RequestParam(defaultValue = "20") long size) {
        return Result.ok(qualityService.equipmentMissingPerfStd(current, size));
    }

    /** 设备无部件 */
    @GetMapping("/equipment/without-component")
    public Result<Page<Equipment>> withoutComponent(@RequestParam(defaultValue = "1") long current,
                                                    @RequestParam(defaultValue = "20") long size) {
        return Result.ok(qualityService.equipmentWithoutComponent(current, size));
    }
}
