package com.fmeca.biz.analysis.md.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.support.tpl.entity.TplFmea;
import com.fmeca.biz.support.tpl.entity.TplPackage;
import com.fmeca.biz.support.tpl.mapper.TplFmeaMapper;
import com.fmeca.biz.support.tpl.mapper.TplPackageMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.factory.FactoryContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内置元件库与系统模板（评审 v3.0 UI 设计 · B1）。
 *
 * 元件库复用模板库表：tpl_package（tpl_no 前缀 TPL-CMP-，eq_category = 元件名）
 * + tpl_fmea（建议 S/O/D + 现有措施 + O 取证来源），由 R__comp_lib_seed.sql 灌入。
 * 系统模板是纯代码常量：键 → 名称 + 推荐元件（元件库类别名），
 * 添加系统时由 BomService 按推荐清单自动关联元件并生成默认 FMEA。
 */
@Service
@RequiredArgsConstructor
public class BomTemplateService {

    /** 元件库模板包编号前缀 */
    public static final String CMP_PKG_PREFIX = "TPL-CMP-";

    /**
     * 内置系统模板：key → 模板。
     * suggestions 为元件库 eq_category（元件名）清单，顺序即挂载顺序。
     */
    public record SysTpl(String key, String name, List<String> suggestions, String suggestionText) {}

    private static final Map<String, SysTpl> SYSTEM_TPL = new LinkedHashMap<>();

    static {
        SYSTEM_TPL.put("drive", new SysTpl("drive", "传动系统",
                List.of("三相异步电机", "伺服电机", "减速机", "联轴器", "同步带传动"),
                "三相异步电机、伺服电机、减速机、联轴器、同步带传动"));
        SYSTEM_TPL.put("axis", new SysTpl("axis", "直线运动系统",
                List.of("滚珠丝杠", "直线导轨"), "滚珠丝杠、直线导轨"));
        SYSTEM_TPL.put("ctrl", new SysTpl("ctrl", "控制系统",
                List.of("PLC", "24V开关电源"), "PLC、24V开关电源"));
        SYSTEM_TPL.put("detect", new SysTpl("detect", "检测系统",
                List.of("光电开关", "接近开关"), "光电开关、接近开关"));
        SYSTEM_TPL.put("air", new SysTpl("air", "气动系统",
                List.of("气缸", "电磁阀"), "气缸、电磁阀"));
        SYSTEM_TPL.put("power", new SysTpl("power", "供配电系统",
                List.of("断路器", "接触器", "中间继电器"), "断路器、接触器、中间继电器"));
    }

    private final TplPackageMapper packageMapper;
    private final TplFmeaMapper fmeaMapper;

    /** 全部内置系统模板 */
    public List<SysTpl> systemTemplates() {
        return List.copyOf(SYSTEM_TPL.values());
    }

    public SysTpl systemTemplate(String key) {
        SysTpl tpl = SYSTEM_TPL.get(key);
        if (tpl == null) {
            throw new BizException("SYS_TPL_NOT_FOUND", "系统模板不存在：" + key);
        }
        return tpl;
    }

    /** 元件库清单：全局 TPL-CMP-* 已发布模板包（含失效模式条数） */
    public List<TplPackage> componentLibrary() {
        Long factoryId = FactoryContext.require();
        return packageMapper.selectList(new LambdaQueryWrapper<TplPackage>()
                .likeRight(TplPackage::getTplNo, CMP_PKG_PREFIX)
                .eq(TplPackage::getStatus, "PUBLISHED")
                .and(w -> w.eq(TplPackage::getFactoryId, 0L).or().eq(TplPackage::getFactoryId, factoryId))
                .orderByAsc(TplPackage::getId));
    }

    /** 按元件名（eq_category）取元件库模板包；每设备同系统内不允许重复挂同名元件 */
    public TplPackage componentPackageByCategory(String category) {
        Long factoryId = FactoryContext.require();
        TplPackage pkg = packageMapper.selectOne(new LambdaQueryWrapper<TplPackage>()
                .likeRight(TplPackage::getTplNo, CMP_PKG_PREFIX)
                .eq(TplPackage::getStatus, "PUBLISHED")
                .eq(TplPackage::getEqCategory, category.trim())
                .and(w -> w.eq(TplPackage::getFactoryId, 0L).or().eq(TplPackage::getFactoryId, factoryId))
                .last("LIMIT 1"));
        if (pkg == null) {
            throw new BizException("CMP_LIB_NOT_FOUND", "元件库中不存在该元件：" + category);
        }
        return pkg;
    }

    /** 元件库模板包的失效模式清单（按序号） */
    public List<TplFmea> packageItems(Long packageId) {
        return fmeaMapper.selectList(new LambdaQueryWrapper<TplFmea>()
                .eq(TplFmea::getPackageId, packageId)
                .orderByAsc(TplFmea::getSeqNo));
    }
}
