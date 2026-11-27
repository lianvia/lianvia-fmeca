package com.fmeca.admin.md;

import com.fmeca.biz.analysis.md.entity.Workshop;
import com.fmeca.biz.analysis.md.service.WorkshopService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 产线/系统/工位最小接口（M0-05）。
 * 列表与新增均只作用于当前请求的工厂（X-Factory-Id），隔离由租户拦截器保证。
 */
@RestController
@RequestMapping("/md/workshop")
@RequiredArgsConstructor
public class WorkshopController {

    private final WorkshopService workshopService;

    @GetMapping("/list")
    public Result<List<Workshop>> list() {
        return Result.ok(workshopService.list());
    }

    @PostMapping
    public Result<Workshop> create(@RequestBody Workshop body) {
        return Result.ok(workshopService.create(body));
    }
}
