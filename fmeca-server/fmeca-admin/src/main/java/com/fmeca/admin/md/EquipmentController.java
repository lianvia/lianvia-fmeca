package com.fmeca.admin.md;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.service.EquipmentCopyService;
import com.fmeca.biz.analysis.md.service.EquipmentService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 设备台账（M1-02）。
 * 编号由后端生成（EQ-{产线码}-{3位}），接口不接受人工指定。
 */
@RestController
@RequestMapping("/md/equipment")
@RequiredArgsConstructor
public class EquipmentController {

    private final EquipmentService equipmentService;
    private final EquipmentCopyService equipmentCopyService;

    /** 分页列表：产线 / 工位 / 关键性 / 状态 / 关键字 */
    @GetMapping("/page")
    public Result<Page<Equipment>> page(@RequestParam(defaultValue = "1") long current,
                                        @RequestParam(defaultValue = "20") long size,
                                        @RequestParam(required = false) String lineCode,
                                        @RequestParam(required = false) Long workshopId,
                                        @RequestParam(required = false) String criticality,
                                        @RequestParam(required = false) String status,
                                        @RequestParam(required = false) String keyword) {
        return Result.ok(equipmentService.page(current, size, lineCode, workshopId, criticality, status, keyword));
    }

    /** 详情（后续 FMEA / 标准页签挂在这里） */
    @GetMapping("/{id}")
    public Result<Equipment> get(@PathVariable Long id) {
        return Result.ok(equipmentService.get(id));
    }

    @PostMapping
    public Result<Equipment> create(@RequestBody Equipment body) {
        return Result.ok(equipmentService.create(body));
    }

    @PutMapping("/{id}")
    public Result<Equipment> update(@PathVariable Long id, @RequestBody Equipment body) {
        return Result.ok(equipmentService.update(id, body));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        equipmentService.delete(id);
        return Result.ok();
    }

    /**
     * 以现有设备为模板复制（M1-07）：复制设备档案 + 部件清单，编号全部重新生成。
     * 不复制 FMEA / RCM / 标准（模板套用在 M6）。
     */
    @PostMapping("/{id}/copy")
    public Result<Equipment> copy(@PathVariable Long id) {
        return Result.ok(equipmentCopyService.copy(id));
    }
}
