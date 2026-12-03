package com.fmeca.admin.md;

import com.fmeca.biz.analysis.md.entity.Component;
import com.fmeca.biz.analysis.md.service.BomService;
import com.fmeca.biz.analysis.md.service.BomTemplateService;
import com.fmeca.biz.support.tpl.entity.TplFmea;
import com.fmeca.biz.support.tpl.entity.TplPackage;
import com.fmeca.biz.support.tpl.service.TplLibWriteService;
import com.fmeca.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 设备 BOM 拆解（评审 v3.0 UI 设计 · B2）。
 *
 * 流程：GET lib / sys-templates → POST systems（模板自动关联）→
 * POST components（元件库带出默认 FMEA / 自定义）→ DELETE（级联软删）。
 */
@RestController
@RequestMapping("/md/bom")
@RequiredArgsConstructor
public class BomController {

    private final BomService bomService;
    private final BomTemplateService bomTemplateService;
    private final TplLibWriteService tplLibWriteService;

    /** BOM 树：系统 → 元件（含元件库类别与 FMEA 条数） */
    @GetMapping("/systems")
    public Result<List<BomService.SystemNode>> systems(@RequestParam Long equipmentId) {
        return Result.ok(bomService.bomTree(equipmentId));
    }

    /** 添加系统：tplKey（内置模板，自动关联推荐元件）或 sysName（自定义）二选一 */
    @PostMapping("/systems")
    public Result<BomService.CreateSystemResult> createSystem(@RequestBody Map<String, Object> body) {
        Long equipmentId = ((Number) body.get("equipmentId")).longValue();
        String tplKey = (String) body.get("tplKey");
        String sysName = (String) body.get("sysName");
        return Result.ok(bomService.createSystem(equipmentId, tplKey, sysName));
    }

    /** 删除系统（级联软删其下元件与 FMEA） */
    @DeleteMapping("/systems/{id}")
    public Result<BomService.DeleteResult> deleteSystem(@PathVariable Long id) {
        return Result.ok(bomService.deleteSystem(id));
    }

    /** 添加元件：category（元件库名称，带出默认 FMEA）或 cmpName+positionNo（自定义） */
    @PostMapping("/systems/{id}/components")
    public Result<Component> addComponent(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        String category = (String) body.get("category");
        String cmpName = (String) body.get("cmpName");
        String positionNo = (String) body.get("positionNo");
        return Result.ok(bomService.addComponent(id, category, cmpName, positionNo));
    }

    /** 某元件的 FMEA 明细（"查看 FMEA / RCM"弹窗） */
    @GetMapping("/components/{id}/fmea")
    public Result<List<com.fmeca.biz.analysis.fm.entity.FmRecord>> componentFmea(@PathVariable Long id) {
        return Result.ok(bomService.componentFmea(id));
    }

    /** 删除元件（级联软删其 FMEA） */
    @DeleteMapping("/components/{id}")
    public Result<BomService.DeleteResult> deleteComponent(@PathVariable Long id) {
        return Result.ok(bomService.deleteComponent(id));
    }

    // ------------------------------------------------------------ 元件库（可维护）

    /** 内置元件库清单（TPL-CMP-* 已发布模板包，含失效模式条数） */
    @GetMapping("/lib")
    public Result<List<TplPackage>> lib() {
        return Result.ok(bomTemplateService.componentLibrary());
    }

    /** 元件库明细：某元件的全部内置失效模式 + 建议 S/O/D + 推荐策略 */
    @GetMapping("/lib/{packageId}/items")
    public Result<List<TplFmea>> libItems(@PathVariable Long packageId) {
        return Result.ok(bomTemplateService.packageItems(packageId));
    }

    /** 编辑内置 FMEA 条目（建议 S/O/D / 措施 / RCM 策略 / 评分依据），非 null 字段才覆盖 */
    @PutMapping("/lib/{packageId}/items/{itemId}")
    public Result<TplFmea> updateLibItem(@PathVariable Long packageId,
                                         @PathVariable Long itemId,
                                         @RequestBody TplFmea patch) {
        return Result.ok(tplLibWriteService.updateItem(packageId, itemId, patch));
    }

    /** 新增内置 FMEA 条目（seq_no 自动取包内最大值 +1） */
    @PostMapping("/lib/{packageId}/items")
    public Result<TplFmea> addLibItem(@PathVariable Long packageId, @RequestBody TplFmea body) {
        return Result.ok(tplLibWriteService.addItem(packageId, body));
    }

    /** 删除内置 FMEA 条目（逻辑删除，已套用到设备的草稿不受影响） */
    @DeleteMapping("/lib/{packageId}/items/{itemId}")
    public Result<Void> deleteLibItem(@PathVariable Long packageId, @PathVariable Long itemId) {
        tplLibWriteService.deleteItem(packageId, itemId);
        return Result.ok();
    }

    /** 编辑元件库包信息（名称 / 类别 / 来源文档） */
    @PutMapping("/lib/{packageId}")
    public Result<TplPackage> updateLibPackage(@PathVariable Long packageId, @RequestBody TplPackage patch) {
        return Result.ok(tplLibWriteService.updatePackage(packageId, patch));
    }

    /** 内置系统模板（key / 名称 / 推荐元件） */
    @GetMapping("/sys-templates")
    public Result<List<BomTemplateService.SysTpl>> sysTemplates() {
        return Result.ok(bomTemplateService.systemTemplates());
    }
}
