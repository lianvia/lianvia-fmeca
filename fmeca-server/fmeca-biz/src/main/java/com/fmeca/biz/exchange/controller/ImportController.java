package com.fmeca.biz.exchange.controller;

import com.fmeca.biz.exchange.service.AbstractSheetImporter;
import com.fmeca.biz.exchange.service.ComponentSheetImporter;
import com.fmeca.biz.exchange.service.EquipmentSheetImporter;
import com.fmeca.biz.exchange.service.FmeaSheetImporter;
import com.fmeca.biz.exchange.service.RcmSheetImporter;
import com.fmeca.biz.exchange.service.StrategySheetImporter;
import com.fmeca.biz.exchange.support.ImportCommitResult;
import com.fmeca.biz.exchange.support.ImportPreview;
import com.fmeca.biz.exchange.support.SheetCode;
import com.fmeca.common.api.Result;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

/**
 * 两阶段导入入口（M5-01，03 §5.10）。
 *
 * 预检 POST /import/{sheet}/preview：不落库，返回行级错误报告；
 * 提交 POST /import/{sheet}/commit?strategy=&onlyPassed=：整批一个事务。
 * {sheet} 取 01E（设备）/ 01C（部件）/ 02（FMEA）；03/04 在 M5-02 接入。
 */
@RestController
public class ImportController {

    private final EquipmentSheetImporter equipmentImporter;
    private final ComponentSheetImporter componentImporter;
    private final FmeaSheetImporter fmeaImporter;
    private final RcmSheetImporter rcmImporter;
    private final StrategySheetImporter strategyImporter;

    public ImportController(EquipmentSheetImporter equipmentImporter,
                            ComponentSheetImporter componentImporter,
                            FmeaSheetImporter fmeaImporter,
                            RcmSheetImporter rcmImporter,
                            StrategySheetImporter strategyImporter) {
        this.equipmentImporter = equipmentImporter;
        this.componentImporter = componentImporter;
        this.fmeaImporter = fmeaImporter;
        this.rcmImporter = rcmImporter;
        this.strategyImporter = strategyImporter;
    }

    @PostMapping("/import/{sheet}/preview")
    public Result<ImportPreview> preview(@PathVariable String sheet,
                                         @RequestParam("file") MultipartFile file) throws IOException {
        SheetCode code = SheetCode.of(sheet);
        return Result.ok(importer(code).preview(file.getBytes()));
    }

    @PostMapping("/import/{sheet}/commit")
    public Result<ImportCommitResult> commit(@PathVariable String sheet,
                                             @RequestParam("file") MultipartFile file,
                                             @RequestParam(defaultValue = "CREATE") String strategy,
                                             @RequestParam(defaultValue = "true") boolean onlyPassed) throws IOException {
        SheetCode code = SheetCode.of(sheet);
        AbstractSheetImporter.Mode mode = switch (strategy == null ? "" : strategy.trim().toUpperCase()) {
            case "UPDATE" -> AbstractSheetImporter.Mode.UPDATE;
            case "SKIP" -> AbstractSheetImporter.Mode.SKIP;
            case "CREATE" -> AbstractSheetImporter.Mode.CREATE;
            default -> throw new IllegalArgumentException("strategy 只能是 UPDATE / SKIP / CREATE");
        };
        return Result.ok(importer(code).commit(file.getBytes(), mode, onlyPassed));
    }

    /** 模板列清单（M5-03 模板导出与前端向导共用） */
    @org.springframework.web.bind.annotation.GetMapping("/import/headers")
    public Result<Map<String, Object>> headers() {
        return Result.ok(Map.of(
                "01E", EquipmentSheetImporter.HEADERS,
                "01C", ComponentSheetImporter.HEADERS,
                "02", FmeaSheetImporter.HEADERS,
                "03", RcmSheetImporter.HEADERS,
                "04", StrategySheetImporter.HEADERS));
    }

    private AbstractSheetImporter<?> importer(SheetCode code) {
        return switch (code) {
            case EQUIPMENT -> equipmentImporter;
            case COMPONENT -> componentImporter;
            case FMEA -> fmeaImporter;
            case RCM -> rcmImporter;
            case STRATEGY -> strategyImporter;
        };
    }
}
