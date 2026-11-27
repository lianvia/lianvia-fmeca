package com.fmeca.admin.md;

import com.fmeca.biz.analysis.md.entity.Workshop;
import com.fmeca.biz.analysis.md.service.WorkshopService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 产线 / 系统 / 工位三级树（M1-01）。
 * 所有读写只作用于当前请求的工厂（X-Factory-Id），隔离由租户拦截器保证。
 */
@RestController
@RequestMapping("/md/workshop")
@RequiredArgsConstructor
public class WorkshopController {

    private final WorkshopService workshopService;

    /** 树形：产线 → 系统 → 工位 */
    @GetMapping("/tree")
    public Result<List<Workshop>> tree() {
        return Result.ok(workshopService.tree());
    }

    /** 平铺列表，可按层级 / 上级 / 关键字筛选 */
    @GetMapping("/list")
    public Result<List<Workshop>> list(@RequestParam(required = false) Integer nodeLevel,
                                       @RequestParam(required = false) Long parentId,
                                       @RequestParam(required = false) String keyword) {
        return Result.ok(workshopService.list(nodeLevel, parentId, keyword));
    }

    /** 产线下拉（设备/部件登记用） */
    @GetMapping("/lines")
    public Result<List<Workshop>> lines(@RequestParam(defaultValue = "true") boolean onlyEnabled) {
        return Result.ok(workshopService.lines(onlyEnabled));
    }

    @GetMapping("/{id}")
    public Result<Workshop> get(@PathVariable Long id) {
        return Result.ok(workshopService.get(id));
    }

    @PostMapping
    public Result<Workshop> create(@RequestBody Workshop body) {
        return Result.ok(workshopService.create(body));
    }

    @PutMapping("/{id}")
    public Result<Workshop> update(@PathVariable Long id, @RequestBody Workshop body) {
        return Result.ok(workshopService.update(id, body));
    }

    /** 启停：enabled=0 停用 / 1 启用 */
    @PutMapping("/{id}/enabled")
    public Result<Workshop> changeEnabled(@PathVariable Long id, @RequestParam boolean enabled) {
        return Result.ok(workshopService.changeEnabled(id, enabled));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        workshopService.delete(id);
        return Result.ok();
    }
}
