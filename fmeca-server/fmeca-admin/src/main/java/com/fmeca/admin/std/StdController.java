package com.fmeca.admin.std;

import com.fmeca.biz.standard.entity.StdDoc;
import com.fmeca.biz.standard.entity.StdInspection;
import com.fmeca.biz.standard.entity.StdLube;
import com.fmeca.biz.standard.entity.StdPatrol;
import com.fmeca.biz.standard.entity.StdPm;
import com.fmeca.biz.standard.service.StdDocService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 维护标准（M4-02）：文档、四类正文与统一视图。
 */
@RestController
@RequestMapping("/std")
@RequiredArgsConstructor
public class StdController {

    private final StdDocService stdDocService;

    @GetMapping("/docs")
    public Result<List<StdDoc>> docs(@RequestParam(required = false) Long equipmentId,
                                     @RequestParam(required = false) String docType,
                                     @RequestParam(required = false) String status) {
        return Result.ok(stdDocService.list(equipmentId, docType, status));
    }

    @GetMapping("/docs/{id}")
    public Result<StdDoc> doc(@PathVariable Long id) {
        return Result.ok(stdDocService.get(id));
    }

    @GetMapping("/docs/no/{docNo}/items")
    public Result<Map<String, Object>> items(@PathVariable String docNo,
                                             @RequestParam(required = false) String version) {
        return Result.ok(stdDocService.items(docNo, version));
    }

    /** 一设备一页：该设备下所有标准汇总（只读） */
    @GetMapping("/docs/equipment/{equipmentId}")
    public Result<List<StdDoc>> equipmentView(@PathVariable Long equipmentId) {
        return Result.ok(stdDocService.equipmentView(equipmentId));
    }

    /** 从已批准策略派生标准草稿 */
    @PostMapping("/docs/from-strategy/{stId}")
    public Result<StdDoc> createFromStrategy(@PathVariable Long stId) {
        return Result.ok(stdDocService.createFromStrategy(stId));
    }

    @PutMapping("/docs/{id}")
    public Result<StdDoc> updateDoc(@PathVariable Long id, @RequestBody StdDoc body) {
        return Result.ok(stdDocService.updateDoc(id, body));
    }

    @PostMapping("/docs/{id}/submit")
    public Result<StdDoc> submit(@PathVariable Long id) {
        return Result.ok(stdDocService.submit(id));
    }

    @PostMapping("/docs/{id}/reject")
    public Result<StdDoc> reject(@PathVariable Long id, @RequestParam String reason) {
        return Result.ok(stdDocService.reject(id, reason));
    }

    @PostMapping("/inspection")
    public Result<StdInspection> saveInspection(@RequestBody StdInspection body) {
        return Result.ok(stdDocService.saveInspection(body));
    }

    @PostMapping("/patrol")
    public Result<StdPatrol> savePatrol(@RequestBody StdPatrol body) {
        return Result.ok(stdDocService.savePatrol(body));
    }

    @PostMapping("/lube")
    public Result<StdLube> saveLube(@RequestBody StdLube body) {
        return Result.ok(stdDocService.saveLube(body));
    }

    @PostMapping("/pm")
    public Result<StdPm> savePm(@RequestBody StdPm body) {
        return Result.ok(stdDocService.savePm(body));
    }

    @DeleteMapping("/{docType}/{itemId}")
    public Result<Void> deleteItem(@PathVariable String docType, @PathVariable Long itemId) {
        stdDocService.deleteItem(docType.toUpperCase(), itemId);
        return Result.ok(null);
    }
}
