package com.fmeca.admin.md;

import com.fmeca.biz.analysis.md.entity.Factory;
import com.fmeca.biz.analysis.md.service.FactoryService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 工厂基础 CRUD（M0-05） */
@RestController
@RequestMapping("/md/factory")
@RequiredArgsConstructor
public class FactoryController {

    private final FactoryService factoryService;

    @GetMapping("/list")
    public Result<List<Factory>> list() {
        return Result.ok(factoryService.list());
    }

    @GetMapping("/{id}")
    public Result<Factory> get(@PathVariable Long id) {
        return Result.ok(factoryService.get(id));
    }

    @PostMapping
    public Result<Factory> create(@RequestBody Factory body) {
        return Result.ok(factoryService.create(body));
    }

    @PutMapping("/{id}")
    public Result<Factory> update(@PathVariable Long id, @RequestBody Factory body) {
        return Result.ok(factoryService.update(id, body));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        factoryService.delete(id);
        return Result.ok();
    }
}
