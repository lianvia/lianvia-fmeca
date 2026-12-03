package com.fmeca.biz.exchange.controller;

import com.fmeca.biz.exchange.export.ListExportService;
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

    public ExportController(TemplateExportService templateExportService,
                            ListExportService listExportService) {
        this.templateExportService = templateExportService;
        this.listExportService = listExportService;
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

    private ResponseEntity<byte[]> attachment(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }
}
