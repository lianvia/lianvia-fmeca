package com.fmeca.biz.exchange.service;

import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.entity.Workshop;
import com.fmeca.biz.analysis.md.mapper.EquipmentMapper;
import com.fmeca.biz.analysis.md.service.EquipmentService;
import com.fmeca.biz.exchange.support.DictLabelResolver;
import com.fmeca.biz.exchange.support.ImportRefs;
import com.fmeca.biz.exchange.support.RowError;
import com.fmeca.biz.exchange.support.SheetCode;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 01E 设备与部件（设备）导入（M5-01）。
 * 列清单与 M5-03 模板导出共用 {@link #HEADERS}，保证"模板→填值→回导"闭环。
 */
@Service
public class EquipmentSheetImporter extends AbstractSheetImporter<Equipment> {

    public static final List<String> HEADERS = List.of(
            "设备编号", "设备名称", "制造商", "型号规格", "序列号", "安装位置", "产线/工位",
            "设备功能", "性能标准", "关键性", "运行小时/循环", "运行小时计量来源",
            "工况/负载", "环境条件", "安全/质量/环境后果", "资料来源", "现场走查日期",
            "分析团队", "编制人", "版本", "编制日期", "复审日期", "投运日期", "EAM设备编号", "备注");

    private static final Pattern EQ_NO = Pattern.compile("^EQ-[A-Z][A-Z0-9]{1,7}-\\d{3}$");

    private final EquipmentService equipmentService;
    private final EquipmentMapper equipmentMapper;
    private final ImportRefs importRefs;
    private final DictLabelResolver dict;

    public EquipmentSheetImporter(EquipmentService equipmentService, EquipmentMapper equipmentMapper,
                                  ImportRefs importRefs, DictLabelResolver dict) {
        this.equipmentService = equipmentService;
        this.equipmentMapper = equipmentMapper;
        this.importRefs = importRefs;
        this.dict = dict;
    }

    @Override
    protected SheetCode sheet() {
        return SheetCode.EQUIPMENT;
    }

    @Override
    protected List<String> headers() {
        return HEADERS;
    }

    @Override
    protected String bizNoColumn() {
        return "设备编号";
    }

    @Override
    protected Parsed<Equipment> convert(Map<String, String> row, int rowNo,
                                        ImportRefs refs, DictLabelResolver d, List<RowError> errors) {
        String eqNo = text(row, "设备编号");
        if (!eqNo.isEmpty() && !EQ_NO.matcher(eqNo).matches()) {
            errors.add(new RowError(rowNo, "设备编号", "编号格式应为 EQ-{产线码}-三位数字：" + eqNo));
        }

        Equipment eq = new Equipment();
        eq.setEqNo(eqNo.isEmpty() ? null : eqNo);
        eq.setEqName(require(row, rowNo, "设备名称", errors));
        eq.setFunctionDesc(require(row, rowNo, "设备功能", errors));
        eq.setPerfStd(require(row, rowNo, "性能标准", errors));
        eq.setSourceDoc(require(row, rowNo, "资料来源", errors));
        eq.setCommissionDate(requireDate(row, rowNo, "投运日期", errors));

        // 产线/工位：按节点名精确匹配，同名多节点报错
        String station = text(row, "产线/工位");
        if (station.isEmpty()) {
            errors.add(new RowError(rowNo, "产线/工位", "不能为空"));
        } else {
            List<Workshop> hits = refs.workshopsByName().get(station);
            if (hits == null || hits.isEmpty()) {
                errors.add(new RowError(rowNo, "产线/工位", "工位不存在：" + station));
            } else if (hits.size() > 1) {
                errors.add(new RowError(rowNo, "产线/工位", "工位名称不唯一（" + hits.size() + " 个同名节点）：" + station));
            } else {
                eq.setWorkshopId(hits.get(0).getId());
            }
        }

        String crit = d.criticalityCode(text(row, "关键性"));
        if (crit == null && !text(row, "关键性").isEmpty()) {
            errors.add(new RowError(rowNo, "关键性", "枚举值应为 高/中/低：" + text(row, "关键性")));
        }
        eq.setCriticality(crit == null ? "MID" : crit);

        eq.setRunHours(decVal(row, "运行小时/循环", rowNo, errors));
        eq.setRunSource(mapRunSource(text(row, "运行小时计量来源"), rowNo, errors));

        eq.setManufacturer(text(row, "制造商"));
        eq.setModelSpec(text(row, "型号规格"));
        eq.setSerialNo(text(row, "序列号"));
        eq.setLocation(text(row, "安装位置"));
        eq.setLoadCondition(require(row, rowNo, "工况/负载", errors));
        eq.setEnvCondition(require(row, rowNo, "环境条件", errors));
        eq.setConsequenceDesc(require(row, rowNo, "安全/质量/环境后果", errors));
        eq.setWalkthroughDate(dateVal(row, "现场走查日期", rowNo, errors));
        eq.setTeam(text(row, "分析团队"));

        Long preparedBy = resolveUser(row, rowNo, "编制人", refs, errors, true);
        eq.setPreparedBy(preparedBy);
        eq.setDocVersion(require(row, rowNo, "版本", errors));
        eq.setPreparedDate(requireDate(row, rowNo, "编制日期", errors));
        eq.setReviewDate(requireDate(row, rowNo, "复审日期", errors));
        eq.setEamEqNo(text(row, "EAM设备编号"));
        eq.setRemark(text(row, "备注"));

        if (hasRowErrors(errors, rowNo)) {
            // 行内存在错误：返回 null 由基类计为失败行
            return null;
        }
        return new Parsed<>(eqNo.isEmpty() ? null : eqNo, eq);
    }

    @Override
    protected Equipment findExisting(String bizNo, ImportRefs refs) {
        return refs.equipmentByNo().get(bizNo);
    }

    @Override
    protected void insert(Equipment entity) {
        equipmentService.createImported(entity, entity.getEqNo());
    }

    @Override
    protected void update(Equipment existing, Equipment entity) {
        existing.setEqName(entity.getEqName());
        existing.setFunctionDesc(entity.getFunctionDesc());
        existing.setPerfStd(entity.getPerfStd());
        existing.setSourceDoc(entity.getSourceDoc());
        existing.setCommissionDate(entity.getCommissionDate());
        existing.setWorkshopId(entity.getWorkshopId());
        existing.setCriticality(entity.getCriticality());
        existing.setRunHours(entity.getRunHours());
        existing.setRunSource(entity.getRunSource());
        existing.setManufacturer(entity.getManufacturer());
        existing.setModelSpec(entity.getModelSpec());
        existing.setSerialNo(entity.getSerialNo());
        existing.setLocation(entity.getLocation());
        existing.setLoadCondition(entity.getLoadCondition());
        existing.setEnvCondition(entity.getEnvCondition());
        existing.setConsequenceDesc(entity.getConsequenceDesc());
        existing.setWalkthroughDate(entity.getWalkthroughDate());
        existing.setTeam(entity.getTeam());
        existing.setPreparedBy(entity.getPreparedBy());
        existing.setDocVersion(entity.getDocVersion());
        existing.setPreparedDate(entity.getPreparedDate());
        existing.setReviewDate(entity.getReviewDate());
        existing.setEamEqNo(entity.getEamEqNo());
        existing.setRemark(entity.getRemark());
        equipmentMapper.updateById(existing);
    }

    @Override
    protected ImportRefs refs() {
        return importRefs;
    }

    @Override
    protected DictLabelResolver dict() {
        return dict;
    }

    private String mapRunSource(String v, int rowNo, List<RowError> errors) {
        if (v.isEmpty()) {
            return "MANUAL";
        }
        return switch (v) {
            case "METER", "计量", "仪表" -> "METER";
            case "MANUAL", "人工", "手动" -> "MANUAL";
            case "EVENT", "事件" -> "EVENT";
            default -> {
                errors.add(new RowError(rowNo, "运行小时计量来源", "枚举值应为 计量/人工/事件：" + v));
                yield null;
            }
        };
    }

    private Long resolveUser(Map<String, String> row, int rowNo, String col,
                             ImportRefs refs, List<RowError> errors, boolean required) {
        String v = text(row, col);
        if (v.isEmpty()) {
            if (required) {
                errors.add(new RowError(rowNo, col, "不能为空"));
            }
            return null;
        }
        Long id = refs.userIdsByNick().get(v);
        if (id == null) {
            errors.add(new RowError(rowNo, col, "按姓名未找到用户：" + v));
        }
        return id;
    }

    private String require(Map<String, String> row, int rowNo, String col, List<RowError> errors) {
        String v = text(row, col);
        if (v.isEmpty()) {
            errors.add(new RowError(rowNo, col, "不能为空"));
        }
        return v;
    }

    private LocalDate requireDate(Map<String, String> row, int rowNo, String col, List<RowError> errors) {
        LocalDate d = dateVal(row, col, rowNo, errors);
        if (d == null && text(row, col).isEmpty()) {
            errors.add(new RowError(rowNo, col, "不能为空"));
        }
        return d;
    }

    private boolean hasRowErrors(List<RowError> errors, int rowNo) {
        return errors.stream().anyMatch(e -> e.row() == rowNo);
    }
}
