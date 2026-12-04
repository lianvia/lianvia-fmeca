package com.fmeca.admin.std;

import com.fmeca.biz.standard.entity.StdDoc;
import com.fmeca.biz.standard.entity.StdSnapshot;
import com.fmeca.biz.standard.service.StdPublishService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 发布快照、版本修订与影响分析（M4-05） */
@RestController
@RequestMapping("/std")
@RequiredArgsConstructor
public class StdPublishController {

    private final StdPublishService publishService;

    /** 一键完成：草稿 → 已发布（跳过 PENDING 与发布批次） */
    @PostMapping("/docs/{id}/finish")
    public Result<StdDoc> finish(@PathVariable Long id) {
        return Result.ok(publishService.finish(id));
    }

    @PostMapping("/docs/{id}/revise")
    public Result<StdDoc> revise(@PathVariable Long id) {
        return Result.ok(publishService.revise(id));
    }

    @PostMapping("/docs/{id}/obsolete")
    public Result<StdDoc> obsolete(@PathVariable Long id) {
        return Result.ok(publishService.obsolete(id));
    }

    @GetMapping("/snapshots")
    public Result<List<StdSnapshot>> snapshots(@RequestParam String docNo,
                                               @RequestParam(required = false) String version) {
        return Result.ok(publishService.snapshots(docNo, version));
    }

    @GetMapping("/snapshots/{id}/verify")
    public Result<Boolean> verify(@PathVariable Long id) {
        return Result.ok(publishService.verify(id));
    }

    /** 上游修订影响分析（不改已发布内容，只生成 RV- 待复核问题） */
    @GetMapping("/impact")
    public Result<List<Map<String, Object>>> impact(@RequestParam(required = false) String fmNo,
                                                    @RequestParam(required = false) String rcmNo,
                                                    @RequestParam(required = false) String stNo) {
        return Result.ok(publishService.impact(fmNo, rcmNo, stNo));
    }
}
