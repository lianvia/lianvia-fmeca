package com.fmeca.biz.exchange.controller;

import com.fmeca.biz.exchange.export.ListExportService;
import com.fmeca.biz.exchange.export.ReleasePackageExportService;
import com.fmeca.biz.exchange.export.StdCardExportService;
import com.fmeca.biz.exchange.export.TemplateExportService;
import com.fmeca.biz.exchange.support.SheetCode;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 导出入口（M5-03）。
 * GET /import/template/{sheet}：空模板（列头+填表说明）；
 * GET /export/{entity}：按当前筛选导出，entity=01E/01C/02/03/04。
 */
@RestController
public class ExportController {

    private final TemplateExportService templateExportService;
    private final ListExportService listExportService;
    private final StdCardExportService stdCardExportService;
    private final ReleasePackageExportService releasePackageExportService;

    public ExportController(TemplateExportService templateExportService,
                            ListExportService listExportService,
                            StdCardExportService stdCardExportService,
                            ReleasePackageExportService releasePackageExportService) {
        this.templateExportService = templateExportService;
        this.listExportService = listExportService;
        this.stdCardExportService = stdCardExportService;
        this.releasePackageExportService = releasePackageExportService;
    }

    @GetMapping("/import/template/{sheet}")
    public ResponseEntity<byte[]> template(@PathVariable String sheet) {
        byte[] bytes = templateExportService.export(sheet);
        return attachment(bytes, "fmeca-template-" + sheet + ".xlsx");
    }

    @GetMapping("/export/{entity}")
    public ResponseEntity<byte[]> export(@PathVariable String entity,
                                         @RequestParam(required = false) Long equipmentId,
                                         @RequestParam(required = false) Long componentId,
                                         @RequestParam(required = false) Long workshopId,
                                         @RequestParam(required = false) Long rcmId,
                                         @RequestParam(required = false) String lineCode,
                                         @RequestParam(required = false) String criticality,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) String riskLevel,
                                         @RequestParam(required = false) String needRcm) {
        SheetCode code = SheetCode.of(entity);
        byte[] bytes = listExportService.export(code, new ListExportService.ExportParams(
                equipmentId, componentId, workshopId, lineCode, criticality, status, keyword,
                riskLevel, needRcm, rcmId));
        String stamp = java.time.LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMddHHmm"));
        return attachment(bytes, "fmeca-" + code.code() + "-" + stamp + ".xlsx");
    }

    /** 标准卡导出（FR-6.7/U15）：一设备一工作簿，types=INSPECT,PATROL,LUBE,PM,SOP 勾选 */
    @GetMapping("/std/export/card")
    public ResponseEntity<byte[]> stdCard(@RequestParam Long equipmentId,
                                          @RequestParam(defaultValue = "INSPECT,PATROL,LUBE,PM,SOP") String types) {
        var set = new java.util.HashSet<String>();
        for (String t : types.split(",")) {
            set.add(t.trim().toUpperCase());
        }
        byte[] bytes = stdCardExportService.export(equipmentId, set);
        return attachment(bytes, "std-card-" + equipmentId + ".xlsx");
    }

    /** 发布包导出（FR-8.10）：结论+15项检查+会签审批页+文档清单（含 checksum） */
    @GetMapping("/release/export/{batchId}")
    public ResponseEntity<byte[]> releasePackage(@PathVariable Long batchId) {
        byte[] bytes = releasePackageExportService.export(batchId);
        return attachment(bytes, "release-package-" + batchId + ".xlsx");
    }

    private ResponseEntity<byte[]> attachment(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }
}
