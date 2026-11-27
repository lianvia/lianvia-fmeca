package com.fmeca.admin.sys;

import com.fmeca.common.api.Result;
import com.fmeca.framework.sys.domain.SysDictFactory;
import com.fmeca.framework.sys.service.DictOverrideService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 工厂级字典覆盖维护（M0-08）。
 * 所有操作只作用于当前请求的工厂（X-Factory-Id）。
 */
@RestController
@RequestMapping("/sys/dict/factory")
@RequiredArgsConstructor
public class DictOverrideController {

    private final DictOverrideService dictOverrideService;

    @GetMapping("/list")
    public Result<List<SysDictFactory>> list(@RequestParam(required = false) String dictType) {
        return Result.ok(dictOverrideService.list(dictType));
    }

    @PostMapping
    public Result<SysDictFactory> save(@RequestBody SysDictFactory body) {
        return Result.ok(dictOverrideService.save(body));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        dictOverrideService.delete(id);
        return Result.ok();
    }
}
