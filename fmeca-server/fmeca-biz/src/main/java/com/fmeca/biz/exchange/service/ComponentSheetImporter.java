package com.fmeca.biz.exchange.service;

import com.fmeca.biz.analysis.md.entity.Component;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.entity.MdSystem;
import com.fmeca.biz.analysis.md.mapper.ComponentMapper;
import com.fmeca.biz.analysis.md.service.ComponentService;
import com.fmeca.biz.exchange.support.DictLabelResolver;
import com.fmeca.biz.exchange.support.ImportRefs;
import com.fmeca.biz.exchange.support.RowError;
import com.fmeca.biz.exchange.support.SheetCode;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 01C 设备与部件（部件）导入（M5-01）。
 */
@Service
public class ComponentSheetImporter extends AbstractSheetImporter<Component> {

    public static final List<String> HEADERS = List.of(
            "部件编号", "设备编号", "系统/工位", "部件类别", "功能", "性能标准", "位号/安装位置",
            "制造商", "型号规格", "数量", "关键性", "运行小时/循环", "特殊工况", "来源文件",
            "确认人", "确认日期", "备注");

    private static final Pattern CMP_NO = Pattern.compile("^CMP-[A-Z][A-Z0-9]{1,7}-\\d{3}$");

    private final ComponentService componentService;
    private final ComponentMapper componentMapper;
    private final ImportRefs importRefs;
    private final DictLabelResolver dict;

    public ComponentSheetImporter(ComponentService componentService, ComponentMapper componentMapper,
                                  ImportRefs importRefs, DictLabelResolver dict) {
        this.componentService = componentService;
        this.componentMapper = componentMapper;
        this.importRefs = importRefs;
        this.dict = dict;
    }

    @Override
    protected SheetCode sheet() {
        return SheetCode.COMPONENT;
    }

    @Override
    protected List<String> headers() {
        return HEADERS;
    }

    @Override
    protected String bizNoColumn() {
        return "部件编号";
    }

    @Override
    protected Parsed<Component> convert(Map<String, String> row, int rowNo,
                                        ImportRefs refs, DictLabelResolver d, List<RowError> errors) {
        String cmpNo = text(row, "部件编号");
        if (!cmpNo.isEmpty() && !CMP_NO.matcher(cmpNo).matches()) {
            errors.add(new RowError(rowNo, "部件编号", "编号格式应为 CMP-{产线码}-三位数字：" + cmpNo));
        }

        Component cmp = new Component();
        cmp.setCmpNo(cmpNo.isEmpty() ? null : cmpNo);

        // 设备引用：按编号查，必须存在
        String eqNo = text(row, "设备编号");
        Equipment eq = eqNo.isEmpty() ? null : refs.equipmentByNo().get(eqNo);
        if (eqNo.isEmpty()) {
            errors.add(new RowError(rowNo, "设备编号", "不能为空"));
        } else if (eq == null) {
            errors.add(new RowError(rowNo, "设备编号", "设备不存在：" + eqNo));
        } else {
            cmp.setEquipmentId(eq.getId());
            cmp.setWorkshopId(eq.getWorkshopId());
        }

        // 系统/工位（可选）：按系统名匹配
        String sysName = text(row, "系统/工位");
        if (!sysName.isEmpty()) {
            MdSystem sys = refs.systemsByName().get(sysName);
            if (sys == null) {
                errors.add(new RowError(rowNo, "系统/工位", "系统不存在：" + sysName));
            } else {
                cmp.setSystemId(sys.getId());
            }
        }

        cmp.setCmpCategory(text(row, "部件类别"));
        cmp.setFunctionDesc(require(row, rowNo, "功能", errors));
        cmp.setPerfStd(require(row, rowNo, "性能标准", errors));
        cmp.setPositionNo(require(row, rowNo, "位号/安装位置", errors));
        cmp.setManufacturer(text(row, "制造商"));
        cmp.setModelSpec(text(row, "型号规格"));
        Integer qty = intVal(row, "数量", rowNo, errors, 1, 999);
        cmp.setQuantity(qty == null ? 1 : qty);

        String crit = d.criticalityCode(text(row, "关键性"));
        if (crit == null && !text(row, "关键性").isEmpty()) {
            errors.add(new RowError(rowNo, "关键性", "枚举值应为 高/中/低：" + text(row, "关键性")));
        }
        cmp.setCriticality(crit == null ? "MID" : crit);

        cmp.setRunHours(decVal(row, "运行小时/循环", rowNo, errors));
        cmp.setSpecialCond(text(row, "特殊工况"));
        cmp.setSourceDoc(require(row, rowNo, "来源文件", errors));

        String confirmedBy = text(row, "确认人");
        if (!confirmedBy.isEmpty()) {
            Long uid = refs.userIdsByNick().get(confirmedBy);
            if (uid == null) {
                errors.add(new RowError(rowNo, "确认人", "按姓名未找到用户：" + confirmedBy));
            } else {
                cmp.setConfirmedBy(uid);
            }
        }
        cmp.setConfirmedDate(dateVal(row, "确认日期", rowNo, errors));
        cmp.setRemark(text(row, "备注"));

        if (hasRowErrors(errors, rowNo)) {
            return null;
        }
        return new Parsed<>(cmpNo.isEmpty() ? null : cmpNo, cmp);
    }

    @Override
    protected Component findExisting(String bizNo, ImportRefs refs) {
        return refs.componentByNo().get(bizNo);
    }

    @Override
    protected void insert(Component entity) {
        componentService.createImported(entity, entity.getCmpNo());
    }

    @Override
    protected void update(Component existing, Component entity) {
        existing.setEquipmentId(entity.getEquipmentId());
        existing.setWorkshopId(entity.getWorkshopId());
        existing.setSystemId(entity.getSystemId());
        existing.setCmpCategory(entity.getCmpCategory());
        existing.setFunctionDesc(entity.getFunctionDesc());
        existing.setPerfStd(entity.getPerfStd());
        existing.setPositionNo(entity.getPositionNo());
        existing.setManufacturer(entity.getManufacturer());
        existing.setModelSpec(entity.getModelSpec());
        existing.setQuantity(entity.getQuantity());
        existing.setCriticality(entity.getCriticality());
        existing.setRunHours(entity.getRunHours());
        existing.setSpecialCond(entity.getSpecialCond());
        existing.setSourceDoc(entity.getSourceDoc());
        existing.setConfirmedBy(entity.getConfirmedBy());
        existing.setConfirmedDate(entity.getConfirmedDate());
        existing.setRemark(entity.getRemark());
        componentMapper.updateById(existing);
    }

    @Override
    protected ImportRefs refs() {
        return importRefs;
    }

    @Override
    protected DictLabelResolver dict() {
        return dict;
    }

    private String require(Map<String, String> row, int rowNo, String col, List<RowError> errors) {
        String v = text(row, col);
        if (v.isEmpty()) {
            errors.add(new RowError(rowNo, col, "不能为空"));
        }
        return v;
    }

    private boolean hasRowErrors(List<RowError> errors, int rowNo) {
        return errors.stream().anyMatch(e -> e.row() == rowNo);
    }
}
