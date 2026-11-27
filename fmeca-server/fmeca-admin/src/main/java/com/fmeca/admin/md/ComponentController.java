package com.fmeca.admin.md;

import com.fmeca.biz.analysis.md.entity.Component;
import com.fmeca.biz.analysis.md.service.ComponentService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 部件台账（M1-03），挂在设备下。
 * 编号 CMP-{产线码}-{3位} 由后端生成，接口不接受人工指定。
 */
@RestController
@RequestMapping("/md/component")
@RequiredArgsConstructor
public class ComponentController {

    private final ComponentService componentService;

    @GetMapping("/list")
    public Result<List<Component>> list(@RequestParam Long equipmentId,
                                        @RequestParam(required = false) String keyword) {
        return Result.ok(componentService.list(equipmentId, keyword));
    }

    @GetMapping("/{id}")
    public Result<Component> get(@PathVariable Long id) {
        return Result.ok(componentService.get(id));
    }

    @PostMapping
    public Result<Component> create(@RequestBody Component body) {
        return Result.ok(componentService.create(body));
    }

    @PutMapping("/{id}")
    public Result<Component> update(@PathVariable Long id, @RequestBody Component body) {
        return Result.ok(componentService.update(id, body));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        componentService.delete(id);
        return Result.ok();
    }
}
