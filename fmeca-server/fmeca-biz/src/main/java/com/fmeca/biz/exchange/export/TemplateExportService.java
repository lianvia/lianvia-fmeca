package com.fmeca.biz.exchange.export;

import cn.idev.excel.FastExcel;
import cn.idev.excel.ExcelWriter;
import cn.idev.excel.write.metadata.WriteSheet;
import com.fmeca.biz.exchange.service.ComponentSheetImporter;
import com.fmeca.biz.exchange.service.EquipmentSheetImporter;
import com.fmeca.biz.exchange.service.FmeaSheetImporter;
import com.fmeca.biz.exchange.service.RcmSheetImporter;
import com.fmeca.biz.exchange.service.StrategySheetImporter;
import com.fmeca.biz.exchange.support.SheetCode;
import com.fmeca.common.exception.BizException;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 空模板导出（M5-03，FR-11.2）：Sheet1=列头（与导入预检同一份 HEADERS 常量），
 * Sheet2=填表说明（必填标记 + 枚举/格式提示）。模板→填值→回导构成 U13 闭环。
 */
@Service
public class TemplateExportService {

    public byte[] export(String sheetCode) {
        SheetCode code = SheetCode.of(sheetCode);
        List<String> headers = headersOf(code);
        List<List<String>> head = headers.stream().map(List::of).toList();
        List<List<String>> notes = notesOf(code).stream()
                .map(n -> List.of(n[0], n[1], n[2]))
                .map(l -> (List<String>) l)
                .toList();
        List<List<String>> noteHead = List.of(List.of("列名"), List.of("必填"), List.of("说明"));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ExcelWriter writer = FastExcel.write(out).build();
        try {
            WriteSheet s1 = FastExcel.writerSheet(0, "导入模板").head(head).build();
            writer.write(new ArrayList<List<String>>(), s1);
            WriteSheet s2 = FastExcel.writerSheet(1, "填表说明").head(noteHead).build();
            writer.write(notes, s2);
        } finally {
            writer.finish();
        }
        return out.toByteArray();
    }

    public static List<String> headersOf(SheetCode code) {
        return switch (code) {
            case EQUIPMENT -> EquipmentSheetImporter.HEADERS;
            case COMPONENT -> ComponentSheetImporter.HEADERS;
            case FMEA -> FmeaSheetImporter.HEADERS;
            case RCM -> RcmSheetImporter.HEADERS;
            case STRATEGY -> StrategySheetImporter.HEADERS;
        };
    }

    /** {列名, 必填(Y/否/条件), 说明} */
    private static List<String[]> notesOf(SheetCode code) {
        return switch (code) {
            case EQUIPMENT -> List.of(
                new String[]{"设备编号", "否", "EQ-{产线码}-三位数字；留空自动生成"},
                new String[]{"设备名称", "是", ""},
                new String[]{"制造商", "否", ""}, new String[]{"型号规格", "否", ""},
                new String[]{"序列号", "否", ""}, new String[]{"安装位置", "否", ""},
                new String[]{"产线/工位", "是", "按工位树节点名精确匹配，如 PK1-S2-W1"},
                new String[]{"设备功能", "是", "动词+对象描述"},
                new String[]{"性能标准", "是", "可判定、尽量量化"},
                new String[]{"关键性", "是", "高/中/低，留空默认中"},
                new String[]{"运行小时/循环", "否", ""},
                new String[]{"运行小时计量来源", "否", "计量/人工/事件"},
                new String[]{"工况/负载", "是", ""}, new String[]{"环境条件", "是", ""},
                new String[]{"安全/质量/环境后果", "是", ""},
                new String[]{"资料来源", "是", "文件编号+版本"},
                new String[]{"现场走查日期", "否", "yyyy-MM-dd"},
                new String[]{"分析团队", "否", ""},
                new String[]{"编制人", "是", "按用户姓名匹配"},
                new String[]{"版本", "是", ""},
                new String[]{"编制日期", "是", "yyyy-MM-dd"},
                new String[]{"复审日期", "是", "yyyy-MM-dd"},
                new String[]{"投运日期", "是", "新设备 O≠1 校验依据"},
                new String[]{"EAM设备编号", "否", "外部映射，本期不集成"},
                new String[]{"备注", "否", ""});
            case COMPONENT -> List.of(
                new String[]{"部件编号", "否", "CMP-{产线码}-三位数字；留空自动生成"},
                new String[]{"设备编号", "是", "必须已存在"},
                new String[]{"系统/工位", "否", "按系统名匹配"},
                new String[]{"部件类别", "否", ""},
                new String[]{"功能", "是", ""},
                new String[]{"性能标准", "是", "可判定"},
                new String[]{"位号/安装位置", "是", "同设备内唯一"},
                new String[]{"制造商", "否", ""}, new String[]{"型号规格", "否", ""},
                new String[]{"数量", "否", "整数，默认 1"},
                new String[]{"关键性", "是", "高/中/低"},
                new String[]{"运行小时/循环", "否", ""},
                new String[]{"特殊工况", "否", ""},
                new String[]{"来源文件", "是", ""},
                new String[]{"确认人", "否", "按用户姓名匹配"},
                new String[]{"确认日期", "否", "yyyy-MM-dd"},
                new String[]{"备注", "否", ""});
            case FMEA -> List.of(
                new String[]{"FMEA编号", "否", "FM-三位数字；留空自动生成"},
                new String[]{"设备编号", "是", "必须已存在"},
                new String[]{"部件编号", "是", "必须属于该设备"},
                new String[]{"功能", "是", ""}, new String[]{"性能标准", "是", ""},
                new String[]{"功能失效", "是", ""}, new String[]{"失效模式", "是", "一行一个模式"},
                new String[]{"失效原因/机理", "是", "写成因链"},
                new String[]{"局部影响", "是", ""},
                new String[]{"最终影响", "是", "S 打分依据"},
                new String[]{"严重后果", "是", "是/否/待确认"},
                new String[]{"现有预防措施", "是", "无则填 无"},
                new String[]{"现有探测措施", "是", "无则填 无，影响 D 校验"},
                new String[]{"S", "是", "1~10"}, new String[]{"O", "是", "1~10"}, new String[]{"D", "是", "1~10"},
                new String[]{"RPN", "否", "AUTO 系统计算，忽略导入值"},
                new String[]{"风险等级", "否", "AUTO"},
                new String[]{"是否需进一步RCM", "否", "AUTO"},
                new String[]{"行动优先级", "否", "AUTO"},
                new String[]{"评分及数据依据", "是", "≥20 字，含文件编号/日期"},
                new String[]{"O取证来源", "是", "本设备台账/同类设备统计/厂家寿命数据/专家估计"},
                new String[]{"建议改进/维护措施", "是", "须指明目标降项"},
                new String[]{"目标降项", "是", "S/O/D/多项"},
                new String[]{"预期目标分值", "否", "1~10"},
                new String[]{"责任部门", "是", "岗位名或数字 id"},
                new String[]{"计划完成日", "是", "yyyy-MM-dd，不接受待定"},
                new String[]{"复评S", "否", "1~10"}, new String[]{"复评O", "否", ""}, new String[]{"复评D", "否", ""},
                new String[]{"措施验证日期", "否", "填复评分值时必填"},
                new String[]{"处置结论/不安排理由", "是", "转RCM/转策略，或不安排+替代控制"},
                new String[]{"关联RCM编号", "否", "下游生成，导入忽略"});
            case RCM -> List.of(
                new String[]{"RCM编号", "否", "RCM-三位数字；留空自动生成"},
                new String[]{"FMEA编号", "是", "一失效模式一 RCM"},
                new String[]{"后果类别", "是", "隐蔽/安全/环境/运行/质量/非运行/组合"},
                new String[]{"安全/环境后果", "是", "是/否/待验证，留空=待确认"},
                new String[]{"隐蔽功能/保护功能", "是", "同上；=是 时触发 D≥8 与测试要求校验"},
                new String[]{"可识别劣化征兆", "是", "是/否/待验证"},
                new String[]{"P-F间隔", "否", "含单位"},
                new String[]{"P-F间隔依据", "是", ""},
                new String[]{"状态任务有效可行", "是", "是/否/待验证"},
                new String[]{"状态任务内容/测点", "条件", "=是 必填"},
                new String[]{"定期恢复任务适用", "是", "是/否/待验证"},
                new String[]{"恢复任务及依据", "条件", "=是 必填"},
                new String[]{"定期更换任务适用", "是", "是/否/待验证"},
                new String[]{"更换依据/寿命数据", "条件", "=是 必填"},
                new String[]{"隐蔽功能测试要求", "条件", "隐蔽功能=是 必填"},
                new String[]{"无适用主动任务时的处置", "条件", "三项均为否 必填"},
                new String[]{"最终RCM策略", "是", "状态监测/定期检查/定期恢复/定期更换/隐蔽功能测试/故障后维修/设计改进/组合策略/待评审"},
                new String[]{"策略选择依据", "是", "关联 8~20 列的判断"},
                new String[]{"初始周期/触发条件", "是", ""},
                new String[]{"周期依据", "是", ""},
                new String[]{"验证指标", "是", ""},
                new String[]{"评审结论", "否", ""},
                new String[]{"评审人", "条件", "状态=已批准 必填（按姓名匹配）"},
                new String[]{"评审日期", "条件", "状态=已批准 必填"},
                new String[]{"状态", "否", "草稿/待评审/已批准/退回修改/已停用；留空=草稿"});
            case STRATEGY -> List.of(
                new String[]{"策略编号", "否", "ST-三位数字；留空自动生成"},
                new String[]{"RCM编号", "是", "必须已存在"},
                new String[]{"任务类型", "是", "状态监测/定期检查/定期恢复/定期更换/功能测试/润滑/改进/故障后维修"},
                new String[]{"任务名称", "是", ""},
                new String[]{"任务对象/测点", "是", ""},
                new String[]{"适用且有效", "是", "是/否/待验证"},
                new String[]{"有效性依据", "是", ""},
                new String[]{"周期单位", "是", "班/天/周/月/季/年/运行小时/循环次数/事件触发/状态触发"},
                new String[]{"初始周期", "是", "大于 0"},
                new String[]{"周期依据", "是", "禁含“仅RPN”"},
                new String[]{"P-F间隔", "否", ""},
                new String[]{"预警窗口是否足够", "是", "=否 不可提交"},
                new String[]{"计量来源", "条件", "周期单位为运行小时/循环次数/事件/状态触发 必填"},
                new String[]{"当前累计值", "条件", "同上"},
                new String[]{"试运行周期", "否", ""},
                new String[]{"验证指标", "是", ""},
                new String[]{"验证目标", "是", ""},
                new String[]{"验证结果", "否", "试运行到期必填"},
                new String[]{"调整后周期", "否", "变更需理由"},
                new String[]{"责任岗位", "否", "按岗位名匹配"},
                new String[]{"批准人", "条件", "状态=已批准 必填"},
                new String[]{"批准日期", "条件", "状态=已批准 必填"},
                new String[]{"状态", "否", "草稿/待评审/已批准/退回修改/已停用；留空=草稿"},
                new String[]{"备注", "否", ""});
        };
    }
}
