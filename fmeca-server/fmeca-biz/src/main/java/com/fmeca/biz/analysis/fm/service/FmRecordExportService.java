package com.fmeca.biz.analysis.fm.service;

import cn.idev.excel.FastExcel;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * FMEA 列表导出（M2-09）。
 * 复用列表的筛选与默认排序，输出 xlsx；表头含中文与单位，避免乱码。
 */
@Service
@RequiredArgsConstructor
public class FmRecordExportService {

    private static final Map<String, String> RISK = Map.of(
            "EXTREME", "极高", "HIGH", "高", "MEDIUM", "中", "LOW", "低");
    private static final Map<String, String> PRIORITY = Map.of(
            "URGENT", "紧急", "PLAN", "计划", "EVAL", "评估", "ROUTINE", "常规");
    private static final Map<String, String> STATUS = Map.of(
            "DRAFT", "草稿", "PENDING", "待评审", "APPROVED", "已批准",
            "RETURNED", "已退回", "DISABLED", "已停用");

    private final FmRecordService fmRecordService;

    public byte[] export(Long equipmentId, Long componentId, String riskLevel,
                         String needRcm, String status, String keyword) {
        List<FmRecord> records = fmRecordService.list(
                equipmentId, componentId, riskLevel, needRcm, status, keyword);

        List<List<String>> head = List.of(
                List.of("FMEA编号"), List.of("设备ID"), List.of("部件ID"),
                List.of("功能"), List.of("性能标准"), List.of("失效模式"), List.of("失效原因/机理"),
                List.of("S（严重度）"), List.of("O（频度）"), List.of("D（探测度）"),
                List.of("RPN"), List.of("风险等级"), List.of("需RCM"), List.of("行动优先级"), List.of("状态"),
                List.of("复评S"), List.of("复评O"), List.of("复评D"), List.of("复评RPN"),
                List.of("风险降低率（%）"));

        List<List<Object>> data = new ArrayList<>(records.size());
        for (FmRecord r : records) {
            List<Object> row = new ArrayList<>(20);
            row.add(text(r.getFmNo()));
            row.add(r.getEquipmentId());
            row.add(r.getComponentId());
            row.add(text(r.getFunctionDesc()));
            row.add(text(r.getPerfStd()));
            row.add(text(r.getFailureMode()));
            row.add(text(r.getFailureCause()));
            row.add(r.getS());
            row.add(r.getO());
            row.add(r.getD());
            row.add(r.getRpn());
            row.add(RISK.getOrDefault(r.getRiskLevel(), ""));
            row.add("Y".equals(r.getNeedRcm()) ? "是" : "N".equals(r.getNeedRcm()) ? "否" : "");
            row.add(PRIORITY.getOrDefault(r.getActionPriority(), ""));
            row.add(STATUS.getOrDefault(r.getStatus(), ""));
            row.add(r.getRetestS());
            row.add(r.getRetestO());
            row.add(r.getRetestD());
            row.add(r.getRetestRpn());
            row.add(percent(r.getReduceRate()));
            data.add(row);
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        FastExcel.write(out).head(head).sheet("FMEA").doWrite(data);
        return out.toByteArray();
    }

    private String text(String value) {
        return value == null ? "" : value;
    }

    private String percent(BigDecimal rate) {
        if (rate == null) {
            return "";
        }
        return rate.multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP).toPlainString() + "%";
    }
}
