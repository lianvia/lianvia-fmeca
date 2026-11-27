package com.fmeca.biz.support.tpl.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.support.tpl.entity.TplFmea;
import com.fmeca.biz.support.tpl.entity.TplPackage;
import com.fmeca.biz.support.tpl.entity.TplSop;
import com.fmeca.biz.support.tpl.entity.TplStd;
import com.fmeca.biz.support.tpl.mapper.TplFmeaMapper;
import com.fmeca.biz.support.tpl.mapper.TplPackageMapper;
import com.fmeca.biz.support.tpl.mapper.TplSopMapper;
import com.fmeca.biz.support.tpl.mapper.TplStdMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.common.util.PlaceholderUtils;
import com.fmeca.framework.factory.FactoryContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 标准模板库（M1-06）——只读查询。
 *
 * 模板数据由种子脚本灌入（factory_id=0 为全局共享），本卡不做维护界面与套用逻辑（M6）。
 * tpl_* 不参与租户拦截，因此这里显式按「全局模板 + 本厂模板」过滤。
 */
@Service
@RequiredArgsConstructor
public class TplService {

    private final TplPackageMapper packageMapper;
    private final TplFmeaMapper fmeaMapper;
    private final TplStdMapper stdMapper;
    private final TplSopMapper sopMapper;

    /** 模板包列表：可按类别 / 状态 / 关键字筛选，含全局与本厂模板 */
    public List<TplPackage> packages(String category, String status, String keyword) {
        Long factoryId = FactoryContext.require();
        LambdaQueryWrapper<TplPackage> qw = new LambdaQueryWrapper<TplPackage>()
                .and(w -> w.eq(TplPackage::getFactoryId, 0L).or().eq(TplPackage::getFactoryId, factoryId));
        if (category != null && !category.isBlank()) {
            qw.eq(TplPackage::getEqCategory, category.trim());
        }
        if (status != null && !status.isBlank()) {
            qw.eq(TplPackage::getStatus, status.trim().toUpperCase());
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            qw.and(w -> w.like(TplPackage::getTplName, k).or().like(TplPackage::getTplNo, k));
        }
        qw.orderByAsc(TplPackage::getEqCategory, TplPackage::getTplNo, TplPackage::getVersion);
        return packageMapper.selectList(qw);
    }

    /** 模板包详情：包 + 失效模式 / 标准项 / SOP 步骤，按序号排序 */
    public TplPackage detail(Long id) {
        TplPackage pkg = packageMapper.selectById(id);
        if (pkg == null) {
            throw new BizException("TPL_NOT_FOUND", "模板包不存在：" + id);
        }
        pkg.setFmeaList(fmeaMapper.selectList(new LambdaQueryWrapper<TplFmea>()
                .eq(TplFmea::getPackageId, id)
                .orderByAsc(TplFmea::getSeqNo)));
        pkg.setStdList(stdMapper.selectList(new LambdaQueryWrapper<TplStd>()
                .eq(TplStd::getPackageId, id)
                .orderByAsc(TplStd::getStdType, TplStd::getSeqNo)));
        pkg.setSopList(sopMapper.selectList(new LambdaQueryWrapper<TplSop>()
                .eq(TplSop::getPackageId, id)
                .orderByAsc(TplSop::getTplSopNo, TplSop::getStepNo)));
        return pkg;
    }

    /**
     * 占位符自检：列出模板标准项中尚未替换的 {{变量}}。
     * 模板包本身不含具体设备，调用时不传变量表，因此这里得到的是套用前必须填写的全部变量。
     */
    public List<PlaceholderHit> unresolvedPlaceholders(Long packageId) {
        List<TplStd> items = detail(packageId).getStdList();
        List<PlaceholderHit> hits = new ArrayList<>();
        for (TplStd item : items) {
            collect(hits, item, "judgeText", PlaceholderUtils.extract(item.getJudgeText()));
            collect(hits, item, "disposal", PlaceholderUtils.extract(item.getDisposal()));
            collect(hits, item, "recordReq", PlaceholderUtils.extract(item.getRecordReq()));
        }
        return hits;
    }

    private void collect(List<PlaceholderHit> hits, TplStd item, String field, List<String> names) {
        if (!names.isEmpty()) {
            hits.add(new PlaceholderHit(item.getStdType(), item.getSeqNo(), item.getItemName(), field, names));
        }
    }

    /**
     * 占位符命中项。
     *
     * @param stdType      标准类型 INSPECT/PATROL/LUBE/PM
     * @param seqNo        标准项序号
     * @param itemName     标准项名称
     * @param field        命中字段（judgeText / disposal / recordReq）
     * @param placeholders 未替换的变量名
     */
    public record PlaceholderHit(String stdType, Integer seqNo, String itemName,
                                 String field, List<String> placeholders) {
    }
}
