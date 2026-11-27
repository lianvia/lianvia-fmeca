package com.fmeca.admin.tpl;

import com.fmeca.biz.support.tpl.entity.TplPackage;
import com.fmeca.biz.support.tpl.service.TplService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 标准模板库（M1-06）：只读查询 + 占位符自检。
 * 模板维护与套用界面放 M6，本卡只保证数据可查。
 */
@RestController
@RequestMapping("/tpl")
@RequiredArgsConstructor
public class TplController {

    private final TplService tplService;

    @GetMapping("/packages")
    public Result<List<TplPackage>> packages(@RequestParam(required = false) String category,
                                             @RequestParam(required = false) String status,
                                             @RequestParam(required = false) String keyword) {
        return Result.ok(tplService.packages(category, status, keyword));
    }

    /** 模板包详情：含失效模式 / 标准项 / SOP 步骤 */
    @GetMapping("/packages/{id}")
    public Result<TplPackage> detail(@PathVariable Long id) {
        return Result.ok(tplService.detail(id));
    }

    /** 占位符自检：列出未替换的 {{变量}}（套用前必须补齐） */
    @GetMapping("/packages/{id}/placeholders")
    public Result<List<TplService.PlaceholderHit>> placeholders(@PathVariable Long id) {
        return Result.ok(tplService.unresolvedPlaceholders(id));
    }
}
