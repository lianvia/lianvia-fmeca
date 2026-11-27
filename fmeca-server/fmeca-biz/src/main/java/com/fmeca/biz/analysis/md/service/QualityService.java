package com.fmeca.biz.analysis.md.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.mapper.EquipmentMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 基础数据质量检查（M1-08）：只统计、不阻断业务操作。
 *
 * 本卡可落地的检查（主数据现有字段即可判定）：
 * - 设备缺性能标准（perf_std 为空/空白）；
 * - 设备无部件。
 *
 * 挂起项（依赖 M2 表结构，接口字段返回 null 并在 notes 中说明）：
 * - 部件无 FMEA：fm_record 在 M2-01 建立后接入；
 * - 待确认项（TBC/VFY）：主数据无三态字段（见 02 §1.4、01 §7.2.1/7.2.2），
 *   首个三态字段出现在 M2 的 fm_record（severe_consequence 等），届时按同一接口返回实体/字段/详情路由。
 */
@Service
@RequiredArgsConstructor
public class QualityService {

    private static final String NOTE_NO_FMEA = "部件无 FMEA：fm_record 表在 M2-01 建立后接入";
    private static final String NOTE_TBC =
            "待确认项（TBC/VFY）：主数据无三态字段，M2 起随 FMEA / RCM / 标准提供";

    private final EquipmentMapper equipmentMapper;

    /** 首页“数据质量”小组件：只返回统计值，不阻断任何业务 */
    public QualitySummary summary() {
        return new QualitySummary(
                Math.toIntExact(equipmentMapper.selectCount(missingPerfStdWrapper())),
                Math.toIntExact(equipmentMapper.selectCount(withoutComponentWrapper())),
                null,
                null,
                List.of(NOTE_NO_FMEA, NOTE_TBC));
    }

    /** 设备缺性能标准（空或纯空白），分页；每条可按 id 进入设备详情 */
    public Page<Equipment> equipmentMissingPerfStd(long current, long size) {
        return equipmentMapper.selectPage(new Page<>(current, size),
                missingPerfStdWrapper().orderByAsc(Equipment::getEqNo));
    }

    /** 设备无部件，分页；每条可按 id 进入设备详情 */
    public Page<Equipment> equipmentWithoutComponent(long current, long size) {
        return equipmentMapper.selectPage(new Page<>(current, size),
                withoutComponentWrapper().orderByAsc(Equipment::getEqNo));
    }

    // ------------------------------------------------------------------

    private LambdaQueryWrapper<Equipment> missingPerfStdWrapper() {
        return new LambdaQueryWrapper<Equipment>()
                .apply("perf_std IS NULL OR TRIM(perf_std) = ''");
    }

    private LambdaQueryWrapper<Equipment> withoutComponentWrapper() {
        return new LambdaQueryWrapper<Equipment>()
                .notInSql(Equipment::getId,
                        "SELECT equipment_id FROM md_component WHERE deleted = 0 AND equipment_id IS NOT NULL");
    }

    /**
     * 数据质量统计。
     *
     * @param equipmentMissingPerfStd 设备缺性能标准数
     * @param equipmentWithoutComponent 设备无部件数
     * @param componentWithoutFmea    部件无 FMEA 数；null 表示 M2 表结构建立前不可用
     * @param tbcItems                待确认项数（TBC/VFY）；null 表示当前无三态字段可统计
     * @param notes                   未接入检查项的说明（前端直接展示）
     */
    public record QualitySummary(int equipmentMissingPerfStd,
                                 int equipmentWithoutComponent,
                                 Integer componentWithoutFmea,
                                 Integer tbcItems,
                                 List<String> notes) {
    }
}
