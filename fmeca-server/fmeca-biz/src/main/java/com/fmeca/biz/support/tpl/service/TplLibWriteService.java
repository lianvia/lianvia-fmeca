package com.fmeca.biz.support.tpl.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.biz.support.tpl.entity.TplFmea;
import com.fmeca.biz.support.tpl.entity.TplPackage;
import com.fmeca.biz.support.tpl.mapper.TplFmeaMapper;
import com.fmeca.biz.support.tpl.mapper.TplPackageMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

/**
 * 内置元件库维护（tpl_package / tpl_fmea 写操作）。
 *
 * 背景：元件库种子由 R__ 脚本灌入（factory_id=0 全局共享），
 * 本地部署场景下允许在界面直接调整内置 FMEA + RCM 决策：
 * - 种子脚本已改为「存在即跳过」的空更新，界面编辑不会被服务重启覆盖；
 * - S/O/D、取证来源、评分依据等做与 fm_record SAVE 校验器同口径的轻量校验；
 * - 条目增删后同步回写包表的 item_fmea_cnt。
 */
@Service
@RequiredArgsConstructor
public class TplLibWriteService {

    private static final Set<String> O_EVIDENCE_SET = Set.of("LEDGER", "PEER", "VENDOR", "EXPERT");
    private static final Set<String> STRATEGY_SET = Set.of(
            "状态监测", "定期检查", "定期恢复", "定期更换", "隐蔽功能测试",
            "故障后维修", "设计改进", "组合策略", "待评审");
    private static final Set<String> SEVERE_SET = Set.of("Y", "N", "TBC");
    private static final int MIN_HINT = 20;

    private final TplPackageMapper packageMapper;
    private final TplFmeaMapper fmeaMapper;

    /** 编辑内置 FMEA 条目（含建议 S/O/D 与 RCM 推荐策略） */
    @Audit(bizType = "TPL", action = "UPDATE", bizIdParam = "itemId")
    public TplFmea updateItem(Long packageId, Long itemId, TplFmea patch) {
        TplFmea item = requireItem(packageId, itemId);
        applyPatch(item, patch);
        validateItem(item);
        fmeaMapper.updateById(item);
        return fmeaMapper.selectById(itemId);
    }

    /** 新增内置 FMEA 条目：seq_no 自动取包内最大值 +1 */
    @Audit(bizType = "TPL", action = "CREATE", bizIdParam = "packageId")
    public TplFmea addItem(Long packageId, TplFmea body) {
        TplPackage pkg = requirePackage(packageId);
        Integer maxSeq = fmeaMapper.selectList(new LambdaQueryWrapper<TplFmea>()
                .eq(TplFmea::getPackageId, packageId)).stream()
                .map(TplFmea::getSeqNo)
                .filter(s -> s != null)
                .max(Integer::compareTo)
                .orElse(0);
        body.setId(null);
        body.setPackageId(packageId);
        body.setFactoryId(pkg.getFactoryId());
        body.setSeqNo(maxSeq + 1);
        if (body.getSevereConsequence() == null || body.getSevereConsequence().isBlank()) {
            body.setSevereConsequence("N");
        }
        validateItem(body);
        fmeaMapper.insert(body);
        syncCount(packageId);
        return fmeaMapper.selectById(body.getId());
    }

    /** 删除内置 FMEA 条目（逻辑删除；已套用到设备的 FMEA 草稿不受影响） */
    @Audit(bizType = "TPL", action = "DELETE", bizIdParam = "itemId")
    @Transactional(rollbackFor = Exception.class)
    public void deleteItem(Long packageId, Long itemId) {
        requireItem(packageId, itemId);
        fmeaMapper.deleteById(itemId);
        syncCount(packageId);
    }

    /** 编辑元件库包信息（名称 / 类别 / 来源文档） */
    @Audit(bizType = "TPL", action = "UPDATE", bizIdParam = "packageId")
    public TplPackage updatePackage(Long packageId, TplPackage patch) {
        TplPackage pkg = requirePackage(packageId);
        if (patch.getTplName() != null && !patch.getTplName().isBlank()) {
            pkg.setTplName(patch.getTplName().trim());
        }
        if (patch.getEqCategory() != null && !patch.getEqCategory().isBlank()) {
            pkg.setEqCategory(patch.getEqCategory().trim());
        }
        if (patch.getSourceDoc() != null) {
            pkg.setSourceDoc(patch.getSourceDoc().trim());
        }
        packageMapper.updateById(pkg);
        return packageMapper.selectById(packageId);
    }

    // ------------------------------------------------------------------

    private TplPackage requirePackage(Long packageId) {
        TplPackage pkg = packageMapper.selectById(packageId);
        if (pkg == null) {
            throw new BizException("TPL_NOT_FOUND", "元件库包不存在：" + packageId);
        }
        return pkg;
    }

    private TplFmea requireItem(Long packageId, Long itemId) {
        TplFmea item = fmeaMapper.selectById(itemId);
        if (item == null || !item.getPackageId().equals(packageId)) {
            throw new BizException("TPL_ITEM_NOT_FOUND", "内置 FMEA 条目不存在或不属于该元件：" + itemId);
        }
        return item;
    }

    /** patch 语义：非 null 才覆盖（字符串传空串表示清空，数值不传表示不变） */
    private void applyPatch(TplFmea target, TplFmea patch) {
        if (patch.getFunctionDesc() != null) {
            target.setFunctionDesc(blankToNull(patch.getFunctionDesc()));
        }
        if (patch.getPerfStd() != null) {
            target.setPerfStd(blankToNull(patch.getPerfStd()));
        }
        if (patch.getFunctionFailure() != null) {
            target.setFunctionFailure(blankToNull(patch.getFunctionFailure()));
        }
        if (patch.getFailureMode() != null) {
            target.setFailureMode(blankToNull(patch.getFailureMode()));
        }
        if (patch.getFailureCause() != null) {
            target.setFailureCause(blankToNull(patch.getFailureCause()));
        }
        if (patch.getLocalEffect() != null) {
            target.setLocalEffect(blankToNull(patch.getLocalEffect()));
        }
        if (patch.getFinalEffect() != null) {
            target.setFinalEffect(blankToNull(patch.getFinalEffect()));
        }
        if (patch.getSevereConsequence() != null) {
            target.setSevereConsequence(patch.getSevereConsequence().trim().toUpperCase());
        }
        if (patch.getPrevention() != null) {
            target.setPrevention(blankToNull(patch.getPrevention()));
        }
        if (patch.getDetection() != null) {
            target.setDetection(blankToNull(patch.getDetection()));
        }
        if (patch.getOEvidence() != null) {
            String value = patch.getOEvidence().trim().toUpperCase();
            target.setOEvidence(value.isEmpty() ? null : value);
        }
        if (patch.getSuggestS() != null) {
            target.setSuggestS(patch.getSuggestS());
        }
        if (patch.getSuggestO() != null) {
            target.setSuggestO(patch.getSuggestO());
        }
        if (patch.getSuggestD() != null) {
            target.setSuggestD(patch.getSuggestD());
        }
        if (patch.getRecStrategy() != null) {
            target.setRecStrategy(patch.getRecStrategy().trim());
        }
        if (patch.getScoreHint() != null) {
            target.setScoreHint(patch.getScoreHint().trim());
        }
        if (patch.getRcmDecisionJson() != null) {
            target.setRcmDecisionJson(blankToNull(patch.getRcmDecisionJson()));
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** 与 fm_record SAVE 校验器同口径的轻量校验，保证套用生成的草稿能一次通过 */
    private void validateItem(TplFmea item) {
        // 必填（与 tpl_fmea NOT NULL 列一致，避免插入报库约束错）
        for (String[] pair : new String[][]{
                {"失效模式", item.getFailureMode()},
                {"失效原因/机理", item.getFailureCause()},
                {"功能", item.getFunctionDesc()},
                {"性能标准", item.getPerfStd()},
                {"功能失效", item.getFunctionFailure()},
                {"局部影响", item.getLocalEffect()},
                {"最终影响", item.getFinalEffect()}}) {
            if (pair[1] == null || pair[1].isBlank()) {
                throw new BizException("TPL_FIELD_REQUIRED", pair[0] + "不能为空");
            }
        }
        for (String[] pair : new String[][]{
                {"S", String.valueOf(item.getSuggestS())},
                {"O", String.valueOf(item.getSuggestO())},
                {"D", String.valueOf(item.getSuggestD())}}) {
            int value;
            try {
                value = Integer.parseInt(pair[1]);
            } catch (NumberFormatException e) {
                throw new BizException("TPL_FIELD_REQUIRED", "建议 " + pair[0] + " 分不能为空");
            }
            if (value < 1 || value > 10) {
                throw new BizException("TPL_SCORE_RANGE", "建议 " + pair[0] + " 分必须在 1~10 之间");
            }
        }
        if (item.getOEvidence() == null || !O_EVIDENCE_SET.contains(item.getOEvidence())) {
            throw new BizException("TPL_O_EVIDENCE", "O取证来源必须为 LEDGER / PEER / VENDOR / EXPERT 之一");
        }
        if (item.getSevereConsequence() != null && !SEVERE_SET.contains(item.getSevereConsequence())) {
            throw new BizException("TPL_SEVERE", "严重后果只能取 Y / N / TBC");
        }
        if (item.getRecStrategy() != null && !item.getRecStrategy().isBlank()
                && !STRATEGY_SET.contains(item.getRecStrategy())) {
            throw new BizException("TPL_STRATEGY", "RCM 策略必须在策略字典 9 项之内");
        }
        boolean detectionNone = item.getDetection() == null || item.getDetection().isBlank() || "无".equals(item.getDetection());
        if (detectionNone && item.getSuggestD() != null && item.getSuggestD() < 9) {
            throw new BizException("TPL_DETECTION", "现有探测措施为「无」时建议 D 不得小于 9（当前 " + item.getSuggestD() + "）");
        }
        if (item.getScoreHint() == null || item.getScoreHint().trim().length() < MIN_HINT) {
            throw new BizException("TPL_SCORE_HINT", "评分依据不少于 " + MIN_HINT + " 字（需含来源文件与日期）");
        }
    }

    /** 条目增删后回写包表的 item_fmea_cnt，保持 BOM 树「FMEA ×N」角标准确 */
    private void syncCount(Long packageId) {
        TplPackage pkg = packageMapper.selectById(packageId);
        if (pkg == null) {
            return;
        }
        Long count = fmeaMapper.selectCount(new LambdaQueryWrapper<TplFmea>().eq(TplFmea::getPackageId, packageId));
        pkg.setItemFmeaCnt(count.intValue());
        packageMapper.updateById(pkg);
    }
}
