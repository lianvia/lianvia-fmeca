package com.fmeca.biz.exchange.export;

import cn.idev.excel.FastExcel;
import cn.idev.excel.ExcelWriter;
import cn.idev.excel.write.metadata.WriteSheet;
import com.fmeca.biz.release.entity.WfApproval;
import com.fmeca.biz.release.entity.WfCheckItem;
import com.fmeca.biz.release.entity.WfReleaseBatch;
import com.fmeca.biz.release.entity.WfReleaseDoc;
import com.fmeca.biz.release.service.ReleaseBatchService;
import com.fmeca.biz.standard.entity.StdSnapshot;
import com.fmeca.biz.standard.service.StdPublishService;
import com.fmeca.common.exception.BizException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 发布包导出（M5-04，FR-8.10）：一个工作簿多 Sheet——
 * 发布结论（批次+12 项统计）/ 15 项检查表 / 会签审批页 / 文档清单（含快照 checksum）。
 */
@Service
public class ReleasePackageExportService {

    private static final Map<String, String> STAT_LABELS = new LinkedHashMap<>();
    static {
        STAT_LABELS.put("fmeaCount", "FMEA 条目");
        STAT_LABELS.put("needRcmCount", "需 RCM");
        STAT_LABELS.put("rcmCount", "RCM 决策");
        STAT_LABELS.put("approvedRcmCount", "已批准 RCM");
        STAT_LABELS.put("strategyCount", "任务策略");
        STAT_LABELS.put("inspectCount", "点检标准");
        STAT_LABELS.put("patrolCount", "巡检标准");
        STAT_LABELS.put("lubeCount", "润滑标准");
        STAT_LABELS.put("pmCount", "保养任务");
        STAT_LABELS.put("lubePendingCount", "润滑待补");
        STAT_LABELS.put("sopStepCount", "SOP 步骤");
        STAT_LABELS.put("trialCount", "试运行记录");
    }

    private final ReleaseBatchService batchService;
    private final StdPublishService stdPublishService;
    private final ObjectMapper objectMapper;

    public ReleasePackageExportService(ReleaseBatchService batchService,
                                       StdPublishService stdPublishService,
                                       ObjectMapper objectMapper) {
        this.batchService = batchService;
        this.stdPublishService = stdPublishService;
        this.objectMapper = objectMapper;
    }

    public byte[] export(Long batchId) {
        WfReleaseBatch batch = batchService.get(batchId);
        List<WfReleaseDoc> docs = batchService.docs(batchId);
        List<WfCheckItem> checks = batchService.checks(batchId);
        List<WfApproval> approvals = batchService.approvals(batchId);
        Map<String, String> checksums = checksums(docs);
        Map<String, String> effDate = effDates(docs);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ExcelWriter writer = FastExcel.write(out).build();
        try {
            // Sheet 1 发布结论
            List<List<String>> head1 = List.of(List.of("项目"), List.of("内容"));
            List<List<Object>> rows1 = new ArrayList<>();
            rows1.add(List.of("批次编号", nz(batch.getBatchNo())));
            rows1.add(List.of("批次名称", nz(batch.getBatchName())));
            rows1.add(List.of("批次状态", batchStatus(batch.getStatus())));
            rows1.add(List.of("发布结论", nz(batch.getConclusion())));
            rows1.add(List.of("结论说明", nz(batch.getConclusionNote())));
            rows1.add(List.of("批准日期", batch.getApproveDate() == null ? "" : batch.getApproveDate().toString()));
            rows1.add(List.of("受控发布位置", nz(batch.getControlledLocation())));
            rows1.add(List.of("备注", nz(batch.getRemark())));
            appendStats(rows1, batch.getStatsJson());
            writer.write(rows1, FastExcel.writerSheet(0, "发布结论").head(head1).build());

            // Sheet 2 15 项闭环检查表
            List<List<String>> head2 = List.of(List.of("项号"), List.of("检查项"), List.of("判定标准"),
                    List.of("结论"), List.of("证据/说明"), List.of("检查日期"));
            List<List<Object>> rows2 = new ArrayList<>();
            for (WfCheckItem c : checks) {
                rows2.add(List.of(c.getItemNo(), nz(c.getItemName()), nz(c.getJudgeStd()),
                        resultLabel(c.getResult()), nz(c.getEvidence()),
                        c.getCheckedDate() == null ? "" : c.getCheckedDate().toString()));
            }
            writer.write(rows2, FastExcel.writerSheet(1, "15项检查表").head(head2).build());

            // Sheet 3 会签审批页
            List<List<String>> head3 = List.of(List.of("序号"), List.of("会签纪律"), List.of("会签人"),
                    List.of("意见"), List.of("结论"), List.of("会签时间"));
            List<List<Object>> rows3 = new ArrayList<>();
            for (WfApproval a : approvals) {
                rows3.add(List.of(a.getSeqNo(), nz(a.getDiscipline()),
                        a.getApproverId() == null ? "" : a.getApproverId().toString(),
                        nz(a.getOpinion()), resultLabel(a.getResult()),
                        a.getDecidedAt() == null ? "" : a.getDecidedAt().toString()));
            }
            writer.write(rows3, FastExcel.writerSheet(2, "会签审批页").head(head3).build());

            // Sheet 4 文档清单（含快照 checksum）
            List<List<String>> head4 = List.of(List.of("文档编号"), List.of("类型"), List.of("版本"),
                    List.of("生效日期"), List.of("快照校验和（SHA-256）"));
            List<List<Object>> rows4 = new ArrayList<>();
            for (WfReleaseDoc d : docs) {
                rows4.add(List.of(nz(d.getDocNo()), typeLabel(d.getDocType()), nz(d.getVersion()),
                        effDate.getOrDefault(d.getDocNo(), ""),
                        checksums.getOrDefault(d.getDocNo(), "")));
            }
            writer.write(rows4, FastExcel.writerSheet(3, "文档清单").head(head4).build());
        } finally {
            writer.finish();
        }
        return out.toByteArray();
    }

    /** 文档当前版本对应快照的 checksum 与生效日期（BR-6.6.1 不可变快照） */
    private Map<String, String> checksums(List<WfReleaseDoc> docs) {
        Map<String, String> m = new HashMap<>();
        for (WfReleaseDoc d : docs) {
            stdPublishService.snapshots(d.getDocNo(), d.getVersion()).stream()
                    .filter(s -> s.getSupersededByVersion() == null || s.getSupersededByVersion().isBlank())
                    .findFirst()
                    .ifPresent(s -> m.put(d.getDocNo(), nz(s.getChecksum())));
        }
        return m;
    }

    private Map<String, String> effDates(List<WfReleaseDoc> docs) {
        Map<String, String> m = new HashMap<>();
        for (WfReleaseDoc d : docs) {
            stdPublishService.snapshots(d.getDocNo(), d.getVersion()).stream()
                    .filter(s -> s.getSupersededByVersion() == null || s.getSupersededByVersion().isBlank())
                    .findFirst()
                    .ifPresent(s -> m.put(d.getDocNo(), s.getEffectiveDate() == null ? "" : s.getEffectiveDate().toString()));
        }
        return m;
    }

    private void appendStats(List<List<Object>> rows, String statsJson) {
        if (statsJson == null || statsJson.isBlank()) {
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(statsJson);
            rows.add(List.of("—— 发布时 12 项统计 ——", ""));
            STAT_LABELS.forEach((key, label) -> {
                if (node.hasNonNull(key)) {
                    rows.add(List.of(label, node.get(key).asText()));
                }
            });
        } catch (Exception e) {
            rows.add(List.of("统计解析失败", e.getMessage()));
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String batchStatus(String v) {
        return switch (nz(v)) {
            case "DRAFT" -> "草稿";
            case "SIGNING" -> "会签中";
            case "APPROVING" -> "审批中";
            case "RELEASED" -> "已发布";
            case "RETURNED" -> "已退回";
            default -> nz(v);
        };
    }

    private static String resultLabel(String v) {
        return switch (nz(v)) {
            case "PASS" -> "通过";
            case "FAIL" -> "不通过";
            case "PASS_COND" -> "有条件通过";
            case "NA" -> "不适用";
            case "TBC" -> "待检查";
            default -> nz(v);
        };
    }

    private static String typeLabel(String t) {
        return switch (nz(t)) {
            case "INSPECT" -> "点检标准";
            case "PATROL" -> "巡检标准";
            case "LUBE" -> "润滑六定";
            case "PM" -> "保养任务";
            case "SOP" -> "SOP";
            default -> nz(t);
        };
    }
}
