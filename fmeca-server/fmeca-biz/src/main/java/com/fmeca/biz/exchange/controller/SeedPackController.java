package com.fmeca.biz.exchange.controller;

import com.fmeca.biz.exchange.seedpack.SeedPackService;
import com.fmeca.biz.exchange.support.SeedPackPreview;
import com.fmeca.biz.exchange.support.SeedPackResult;
import com.fmeca.common.api.Result;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 种子差异包（M5-05，标准包缩小版）。
 *
 * 导出  GET  /support/seedpack/export：10 张全局种子表 → zip（manifest.json + tables/*.json）；
 * 预检  POST /support/seedpack/preview：不落库，返回逐表 added/updated/unchanged 差异；
 * 提交  POST /support/seedpack/commit?mode=：ADD_ONLY（仅新增）或 MERGE（新增+更新）。
 */
@RestController
public class SeedPackController {

    private final SeedPackService seedPackService;

    public SeedPackController(SeedPackService seedPackService) {
        this.seedPackService = seedPackService;
    }

    @GetMapping("/support/seedpack/export")
    public ResponseEntity<byte[]> export() {
        byte[] zip = seedPackService.export();
        String filename = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + "-seed-pack.zip";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''"
                        + java.net.URLEncoder.encode(filename, StandardCharsets.UTF_8))
                .contentType(MediaType.parseMediaType("application/zip"))
                .body(zip);
    }

    @PostMapping("/support/seedpack/preview")
    public Result<SeedPackPreview> preview(@RequestParam("file") MultipartFile file) throws IOException {
        return Result.ok(seedPackService.preview(file.getBytes()));
    }

    @PostMapping("/support/seedpack/commit")
    public Result<SeedPackResult> commit(@RequestParam("file") MultipartFile file,
                                         @RequestParam(defaultValue = "ADD_ONLY") String mode) throws IOException {
        String m = mode == null ? "" : mode.trim().toUpperCase();
        if (!"ADD_ONLY".equals(m) && !"MERGE".equals(m)) {
            throw new IllegalArgumentException("mode 只能是 ADD_ONLY / MERGE");
        }
        return Result.ok(seedPackService.commit(file.getBytes(), m));
    }
}
