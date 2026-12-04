package com.fmeca.admin.std;

import com.fmeca.biz.standard.entity.PtRoute;
import com.fmeca.biz.standard.entity.PtRouteItem;
import com.fmeca.biz.standard.service.RouteService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 巡检路线（M6-02，FR-6.9~6.11）。
 *
 * - 编排：POST /route/{id}/items（加项）/ DELETE /route/{id}/items/{itemId} / PUT /route/{id}/items/{itemId}/move；
 * - 受控：submit → reject/edit → approve（生成 docType=ROUTE 快照）→ revise/obsolete；
 * - 反查：GET /route/by-std?stdDocNo=SP-001（某条标准被哪些路线引用）。
 */
@RestController
@RequestMapping("/route")
@RequiredArgsConstructor
public class RouteController {

    private final RouteService routeService;

    @GetMapping("/list")
    public Result<List<PtRoute>> list(@RequestParam(required = false) String status,
                                      @RequestParam(required = false) String keyword) {
        return Result.ok(routeService.list(status, keyword));
    }

    @GetMapping("/{id}")
    public Result<PtRoute> get(@PathVariable Long id) {
        return Result.ok(routeService.get(id));
    }

    /** 头 + 项（顺序） */
    @GetMapping("/{id}/detail")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.ok(routeService.detail(id));
    }

    @PostMapping
    public Result<PtRoute> create(@RequestBody PtRoute input) {
        return Result.ok(routeService.create(input));
    }

    @PutMapping("/{id}")
    public Result<PtRoute> updateHead(@PathVariable Long id, @RequestBody PtRoute input) {
        return Result.ok(routeService.updateHead(id, input));
    }

    @PostMapping("/{id}/items")
    public Result<PtRouteItem> addItem(@PathVariable Long id, @RequestBody PtRouteItem input) {
        return Result.ok(routeService.addItem(id, input));
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public Result<Void> removeItem(@PathVariable Long id, @PathVariable Long itemId) {
        routeService.removeItem(id, itemId);
        return Result.ok(null);
    }

    /** 上移/下移（direction=UP/DOWN），返回重排后的项 */
    @PutMapping("/{id}/items/{itemId}/move")
    public Result<List<PtRouteItem>> move(@PathVariable Long id,
                                          @PathVariable Long itemId,
                                          @RequestParam String direction) {
        return Result.ok(routeService.move(id, itemId, direction));
    }

    @PostMapping("/{id}/submit")
    public Result<PtRoute> submit(@PathVariable Long id) {
        return Result.ok(routeService.submit(id));
    }

    @PostMapping("/{id}/reject")
    public Result<PtRoute> reject(@PathVariable Long id, @RequestParam String reason) {
        return Result.ok(routeService.reject(id, reason));
    }

    @PostMapping("/{id}/edit")
    public Result<PtRoute> edit(@PathVariable Long id) {
        return Result.ok(routeService.edit(id));
    }

    /** 发布：生成 docType=ROUTE 快照 */
    /** 一键完成：草稿 → 已发布（跳过 PENDING，仍生成快照） */
    @PostMapping("/{id}/finish")
    public Result<PtRoute> finish(@PathVariable Long id) {
        return Result.ok(routeService.finish(id));
    }

    @PostMapping("/{id}/approve")
    public Result<PtRoute> approve(@PathVariable Long id,
                                   @RequestParam(required = false) Long approverId) {
        return Result.ok(routeService.approve(id, approverId));
    }

    @PostMapping("/{id}/revise")
    public Result<PtRoute> revise(@PathVariable Long id) {
        return Result.ok(routeService.revise(id));
    }

    @PostMapping("/{id}/obsolete")
    public Result<PtRoute> obsolete(@PathVariable Long id) {
        return Result.ok(routeService.obsolete(id));
    }

    /** 某条标准被哪些路线引用（多对多反查） */
    @GetMapping("/by-std")
    public Result<List<Map<String, Object>>> byStd(@RequestParam String stdDocNo) {
        return Result.ok(routeService.routesOfStd(stdDocNo));
    }
}
