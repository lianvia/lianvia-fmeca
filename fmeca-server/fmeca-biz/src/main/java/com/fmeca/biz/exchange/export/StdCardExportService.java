package com.fmeca.biz.exchange.export;

import cn.idev.excel.FastExcel;
import cn.idev.excel.ExcelWriter;
import cn.idev.excel.write.metadata.WriteSheet;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.entity.Post;
import com.fmeca.biz.analysis.md.mapper.PostMapper;
import com.fmeca.biz.analysis.md.service.EquipmentService;
import com.fmeca.biz.standard.entity.StdDoc;
import com.fmeca.biz.standard.entity.StdInspection;
import com.fmeca.biz.standard.entity.StdLube;
import com.fmeca.biz.standard.entity.StdPatrol;
import com.fmeca.biz.standard.entity.StdPm;
import com.fmeca.biz.standard.entity.StdSop;
import com.fmeca.biz.standard.entity.StdSopStep;
import com.fmeca.biz.standard.service.StdDocService;
import com.fmeca.biz.standard.service.StdSopService;
import com.fmeca.common.exception.BizException;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 标准卡导出（M5-04，FR-6.7/U15）：一设备一工作簿，概览 + 各类标准一个 Sheet。
 * 只导 PUBLISHED 当前版（is_current=1）；含审批与版本信息，可分设备打印。
 */
@Service
public class StdCardExportService {

    private static final List<String> TYPES = List.of("INSPECT", "PATROL", "LUBE", "PM", "SOP");

    private final StdDocService stdDocService;
    private final StdSopService stdSopService;
    private final EquipmentService equipmentService;
    private final PostMapper postMapper;

    public StdCardExportService(StdDocService stdDocService, StdSopService stdSopService,
                                EquipmentService equipmentService, PostMapper postMapper) {
        this.stdDocService = stdDocService;
        this.stdSopService = stdSopService;
        this.equipmentService = equipmentService;
        this.postMapper = postMapper;
    }

    public byte[] export(Long equipmentId, Set<String> types) {
        Equipment eq = equipmentService.get(equipmentId);
        List<StdDoc> docs = stdDocService.list(equipmentId, null, "PUBLISHED").stream()
                .filter(d -> types.contains(d.getDocType()))
                .toList();

        Map<Long, String> postNames = new HashMap<>();
        for (Post po : postMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>())) {
            postNames.put(po.getId(), po.getPostName());
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ExcelWriter writer = FastExcel.write(out).build();
        try {
            // Sheet 1 概览：设备信息 + 已发布标准清单
            List<List<String>> ovHead = List.of(
                    List.of("设备编号"), List.of("设备名称"), List.of("型号规格"),
                    List.of("设备功能"), List.of("性能标准"), List.of("关键性"));
            List<List<Object>> ovRows = new ArrayList<>();
            ovRows.add(List.of(nz(eq.getEqNo()), nz(eq.getEqName()), nz(eq.getModelSpec()),
                    nz(eq.getFunctionDesc()), nz(eq.getPerfStd()), crit(eq.getCriticality())));
            WriteSheet s1 = FastExcel.writerSheet(0, "概览").head(ovHead).build();
            writer.write(ovRows, s1);

            List<List<String>> listHead = List.of(
                    List.of("文档编号"), List.of("类型"), List.of("标题"), List.of("版本"),
                    List.of("生效日期"), List.of("责任岗位"), List.of("状态"), List.of("备注"));
            List<List<Object>> listRows = new ArrayList<>();
            for (StdDoc d : docs) {
                listRows.add(List.of(nz(d.getDocNo()), typeLabel(d.getDocType()), nz(d.getTitle()),
                        nz(d.getCurrentVersion()), d.getEffectiveDate() == null ? "" : d.getEffectiveDate().toString(),
                        d.getOwnerPostId() == null ? "" : postNames.getOrDefault(d.getOwnerPostId(), ""),
                        "已发布", nz(d.getRemark())));
            }
            if (listRows.isEmpty()) {
                listRows.add(List.of("（该设备暂无已发布标准）", "", "", "", "", "", "", ""));
            }
            WriteSheet s2 = FastExcel.writerSheet(1, "标准清单").head(listHead).build();
            writer.write(listRows, s2);

            // Sheet 3+：勾选的每类标准一个 Sheet
            int sheetIdx = 2;
            for (String type : TYPES) {
                if (!types.contains(type)) {
                    continue;
                }
                List<StdDoc> typed = docs.stream().filter(d -> d.getDocType().equals(type)).toList();
                if (typed.isEmpty()) {
                    continue;
                }
                WriteSheet s = typeSheet(writer, sheetIdx++, typeLabel(type), typed, postNames);
                if (s != null) {
                    // 占位：typeSheet 内部已 write
                }
            }
        } finally {
            writer.finish();
        }
        return out.toByteArray();
    }

    private WriteSheet typeSheet(ExcelWriter writer, int idx, String label,
                                 List<StdDoc> docs, Map<Long, String> postNames) {
        List<List<Object>> rows = new ArrayList<>();
        List<List<String>> head = null;
        for (StdDoc d : docs) {
            switch (d.getDocType()) {
                case "INSPECT" -> {
                    head = List.of(List.of("序号"), List.of("点检项目"), List.of("检查方法/工具"),
                            List.of("测量位置"), List.of("检查时机"), List.of("频次/周期"),
                            List.of("合格标准"), List.of("异常值/现象"), List.of("异常处置/升级"),
                            List.of("记录要求"), List.of("安全注意事项"),
                            List.of("FMEA编号"), List.of("RCM编号"), List.of("策略编号"), List.of("责任岗位"));
                    int no = 1;
                    for (Object o : stdDocService.rows("INSPECT", d.getDocNo(), d.getCurrentVersion())) {
                        StdInspection r = (StdInspection) o;
                        rows.add(List.of(no++, nz(r.getItemName()), nz(r.getMethod()), nz(r.getMeasurePos()),
                                nz(r.getTiming()), nz(r.getCycleDesc()), judge(r.getJudgeType(),
                                r.getLowerLimit(), r.getUpperLimit(), r.getUnit(), r.getJudgeText()),
                                nz(r.getAbnormal()), nz(r.getDisposal()), nz(r.getRecordReq()), nz(r.getSafetyNote()),
                                nz(r.getFmNo()), nz(r.getRcmNo()), nz(r.getStNo()),
                                r.getPostId() == null ? "" : postNames.getOrDefault(r.getPostId(), "")));
                    }
                }
                case "PATROL" -> {
                    head = List.of(List.of("序号"), List.of("巡检项目"), List.of("测点/传感器"),
                            List.of("方法/工具"), List.of("运行工况"), List.of("周期"),
                            List.of("正常范围"), List.of("预警值"), List.of("停机值"), List.of("单位"),
                            List.of("趋势判断"), List.of("异常处置/升级"), List.of("记录要求"),
                            List.of("FMEA编号"), List.of("RCM编号"), List.of("策略编号"), List.of("责任岗位"));
                    int no = 1;
                    for (Object o : stdDocService.rows("PATROL", d.getDocNo(), d.getCurrentVersion())) {
                        StdPatrol r = (StdPatrol) o;
                        rows.add(List.of(no++, nz(r.getItemName()), nz(r.getMeasurePoint()), nz(r.getMethod()),
                                nz(r.getRunCondition()), nz(r.getCycleDesc()),
                                range(r.getNormalLow(), r.getNormalHigh()),
                                num(r.getWarnValue()), num(r.getStopValue()), nz(r.getUnit()),
                                nz(r.getTrendJudge()), nz(r.getDisposal()), nz(r.getRecordReq()),
                                nz(r.getFmNo()), nz(r.getRcmNo()), nz(r.getStNo()),
                                r.getPostId() == null ? "" : postNames.getOrDefault(r.getPostId(), "")));
                    }
                }
                case "LUBE" -> {
                    head = List.of(List.of("序号"), List.of("润滑属性"), List.of("润滑方式"), List.of("润滑点/位置"),
                            List.of("油品/脂品"), List.of("油品牌号"), List.of("油品规格"), List.of("首次加注量"),
                            List.of("补油周期"), List.of("补油量"), List.of("补油单位"), List.of("补油方法/工具"),
                            List.of("油位/油膜标准"), List.of("换油周期"), List.of("换油量"), List.of("换油方法/工具"),
                            List.of("责任人"), List.of("点检确认"), List.of("异常处置"), List.of("记录要求"),
                            List.of("废油处置"), List.of("FMEA编号"), List.of("RCM编号"), List.of("策略编号"),
                            List.of("完整性"));
                    int no = 1;
                    for (Object o : stdDocService.rows("LUBE", d.getDocNo(), d.getCurrentVersion())) {
                        StdLube r = (StdLube) o;
                        rows.add(List.of(no++, attrLabel(r.getLubeAttr()), nz(r.getLubeMethod()), nz(r.getLubePoint()),
                                nz(r.getOilType()), nz(r.getOilBrand()), nz(r.getOilSpec()), num(r.getFirstFill()),
                                nz(r.getRefillCycle()), num(r.getRefillQty()), nz(r.getRefillUnit()), nz(r.getRefillMethod()),
                                nz(r.getOilLevelStd()), nz(r.getChangeCycle()), num(r.getChangeQty()), nz(r.getChangeMethod()),
                                r.getOwnerId() == null ? "" : postNames.getOrDefault(r.getOwnerId(), ""),
                                nz(r.getCheckConfirm()), nz(r.getDisposal()), nz(r.getRecordReq()), nz(r.getWasteDisposal()),
                                nz(r.getFmNo()), nz(r.getRcmNo()), nz(r.getStNo()),
                                completenessLabel(r.getCompleteness())));
                    }
                }
                case "PM" -> {
                    head = List.of(List.of("序号"), List.of("任务类型"), List.of("任务名称"), List.of("任务内容"),
                            List.of("触发/周期"), List.of("停机要求"), List.of("工具/材料"), List.of("工艺参数"),
                            List.of("质量检查"), List.of("合格标准"), List.of("异常处置"), List.of("责任岗位"),
                            List.of("安全要求"), List.of("是否需要SOP"), List.of("SOP编号"), List.of("记录要求"),
                            List.of("FMEA编号"), List.of("RCM编号"), List.of("策略编号"));
                    int no = 1;
                    for (Object o : stdDocService.rows("PM", d.getDocNo(), d.getCurrentVersion())) {
                        StdPm r = (StdPm) o;
                        rows.add(List.of(no++, taskTypeLabel(r.getTaskType()), nz(r.getTaskName()), nz(r.getTaskContent()),
                                trigger(r.getTriggerType(), r.getTriggerValue(), r.getTriggerUnit()),
                                nz(r.getStopRequirement()), nz(r.getTools()), nz(r.getProcessParam()),
                                nz(r.getQualityCheck()), nz(r.getAcceptStd()), nz(r.getDisposal()),
                                r.getPostId() == null ? "" : postNames.getOrDefault(r.getPostId(), ""),
                                nz(r.getSafetyReq()), yn(r.getNeedSop()), nz(r.getSopDocNo()), nz(r.getRecordReq()),
                                nz(r.getFmNo()), nz(r.getRcmNo()), nz(r.getStNo())));
                    }
                }
                case "SOP" -> {
                    head = List.of(List.of("SOP编号"), List.of("版本"), List.of("SOP标题"), List.of("步骤号"),
                            List.of("作业准备"), List.of("作业活动"), List.of("操作要点"), List.of("工艺参数"),
                            List.of("工具/材料"), List.of("质量检查"), List.of("验收标准"), List.of("异常处置"),
                            List.of("安全要点"), List.of("记录要求"), List.of("责任岗位"), List.of("参考图号"));
                    for (StdSop sop : stdSopService.list(d.getEquipmentId(), "PUBLISHED")) {
                        if (!sop.getDocNo().equals(d.getDocNo())) {
                            continue;
                        }
                        for (StdSopStep st : stdSopService.steps(sop.getId())) {
                            rows.add(List.of(nz(sop.getDocNo()), nz(sop.getVersion()), nz(sop.getSopTitle()),
                                    st.getStepNo(), nz(st.getPreparation()), nz(st.getActivity()), nz(st.getKeyPoint()),
                                    nz(st.getProcessParam()), nz(st.getTools()), nz(st.getQualityCheck()),
                                    nz(st.getAcceptStd()), nz(st.getDisposal()), nz(st.getSafetyNote()),
                                    nz(st.getRecordReq()),
                                    st.getPostId() == null ? "" : postNames.getOrDefault(st.getPostId(), ""),
                                    nz(st.getRefDrawing())));
                        }
                    }
                }
                default -> {
                    return null;
                }
            }
        }
        if (head == null) {
            return null;
        }
        WriteSheet s = FastExcel.writerSheet(idx, label).head(head).build();
        writer.write(rows, s);
        return s;
    }

    // ---------- 辅助 ----------

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static Object num(java.math.BigDecimal v) {
        return v == null ? "" : v;
    }

    private static Object n2(Integer v) {
        return v == null ? "" : v;
    }

    private static String crit(String v) {
        return switch (nz(v)) {
            case "HIGH" -> "高";
            case "MID" -> "中";
            case "LOW" -> "低";
            default -> nz(v);
        };
    }

    private static String typeLabel(String t) {
        return switch (t) {
            case "INSPECT" -> "点检标准";
            case "PATROL" -> "巡检标准";
            case "LUBE" -> "润滑六定";
            case "PM" -> "保养任务";
            case "SOP" -> "SOP";
            default -> nz(t);
        };
    }

    private static String judge(String judgeType, java.math.BigDecimal low,
                                java.math.BigDecimal high, String unit, String text) {
        if ("NUMERIC".equals(nz(judgeType))) {
            String range = (low == null ? "?" : low.toPlainString()) + "~" + (high == null ? "?" : high.toPlainString());
            return range + (unit == null || unit.isBlank() ? "" : " " + unit);
        }
        return text == null ? "" : text;
    }

    private static Object range(java.math.BigDecimal low, java.math.BigDecimal high) {
        if (low == null && high == null) {
            return "";
        }
        return (low == null ? "?" : low.toPlainString()) + "~" + (high == null ? "?" : high.toPlainString());
    }

    private static String attrLabel(String v) {
        return switch (nz(v)) {
            case "OIL" -> "需润滑";
            case "NO_OIL" -> "禁油";
            case "MAINT_FREE" -> "免润滑";
            case "TBC" -> "待确认";
            default -> nz(v);
        };
    }

    private static String completenessLabel(String v) {
        return switch (nz(v)) {
            case "COMPLETE" -> "完整";
            case "PARTIAL" -> "部分完整";
            case "TBC" -> "待补";
            default -> nz(v);
        };
    }

    private static String taskTypeLabel(String v) {
        return switch (nz(v)) {
            case "STATE_MON" -> "状态监测";
            case "PERIODIC_INSPECT" -> "定期检查";
            case "PERIODIC_RESTORE" -> "定期恢复";
            case "PERIODIC_REPLACE" -> "定期更换";
            case "FUNCTION_TEST" -> "功能测试";
            case "LUBE" -> "润滑";
            case "MODIFY" -> "改进";
            case "RUN_TO_FAIL" -> "故障后维修";
            default -> nz(v);
        };
    }

    private static String trigger(String type, java.math.BigDecimal value, String unit) {
        String t = switch (nz(type)) {
            case "TIME" -> "时间";
            case "RUNTIME" -> "运行量";
            case "STATE" -> "状态";
            default -> nz(type);
        };
        if (value == null) {
            return t;
        }
        return t + "：" + value.toPlainString() + (unit == null ? "" : " " + unit);
    }

    private static String yn(String v) {
        return switch (nz(v)) {
            case "Y" -> "是";
            case "N" -> "否";
            default -> nz(v);
        };
    }
}
