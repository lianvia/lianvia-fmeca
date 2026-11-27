package com.fmeca.biz.analysis.sod.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fmeca.biz.analysis.sod.entity.SodCriteria;
import com.fmeca.biz.analysis.sod.entity.SodRule;
import com.fmeca.biz.analysis.sod.entity.SodVersion;
import com.fmeca.biz.analysis.sod.mapper.SodCriteriaMapper;
import com.fmeca.biz.analysis.sod.mapper.SodRuleMapper;
import com.fmeca.biz.analysis.sod.mapper.SodVersionMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * SOD 判据库（M1-05）——只读查阅 + 版本切换。
 *
 * 判据与纪律文本是企标依据，系统内不提供编辑入口（修订走新版本 + 种子脚本），
 * 因此本服务只有查询与"切换启用版本"两个写操作之外的能力。
 */
@Service
@RequiredArgsConstructor
public class SodService {

    private static final Set<String> KINDS = Set.of("S", "O", "D");

    private final SodVersionMapper versionMapper;
    private final SodCriteriaMapper criteriaMapper;
    private final SodRuleMapper ruleMapper;

    /** 版本列表（新版本在前） */
    public List<SodVersion> versions() {
        return versionMapper.selectList(new LambdaQueryWrapper<SodVersion>()
                .orderByDesc(SodVersion::getEffectiveDate)
                .orderByDesc(SodVersion::getId));
    }

    /** 当前启用版本；没有则报错（判据库必须先初始化） */
    public SodVersion activeVersion() {
        SodVersion v = versionMapper.selectOne(new LambdaQueryWrapper<SodVersion>()
                .eq(SodVersion::getIsActive, 1)
                .orderByDesc(SodVersion::getId)
                .last("LIMIT 1"));
        if (v == null) {
            throw new BizException("SOD_VERSION_MISSING", "判据库未初始化：没有启用的 SOD 版本");
        }
        return v;
    }

    public SodVersion getVersion(Long id) {
        SodVersion v = versionMapper.selectById(id);
        if (v == null) {
            throw new BizException("SOD_VERSION_NOT_FOUND", "判据版本不存在：" + id);
        }
        return v;
    }

    /**
     * 按类型 / 分值查判据（查阅页"类型 + 分值"直达）。
     * versionId 为空时使用当前启用版本。
     */
    public List<SodCriteria> criteria(Long versionId, String kind, Integer score) {
        if (kind != null && !kind.isBlank() && !KINDS.contains(kind.toUpperCase())) {
            throw new BizException("SOD_KIND_INVALID", "判据类型只能是 S / O / D");
        }
        if (score != null && (score < 1 || score > 10)) {
            throw new BizException("SOD_SCORE_INVALID", "分值只能是 1~10 的整数");
        }
        Long vid = versionId != null ? getVersion(versionId).getId() : activeVersion().getId();
        LambdaQueryWrapper<SodCriteria> qw = new LambdaQueryWrapper<SodCriteria>()
                .eq(SodCriteria::getVersionId, vid);
        if (kind != null && !kind.isBlank()) {
            qw.eq(SodCriteria::getKind, kind.toUpperCase());
        }
        if (score != null) {
            qw.eq(SodCriteria::getScore, score);
        }
        qw.orderByAsc(SodCriteria::getScore);
        // 查阅页按 S → O → D、分值 1~10 顺序展示
        List<SodCriteria> list = criteriaMapper.selectList(qw);
        list.sort((a, b) -> {
            int k = Integer.compare(kindOrder(a.getKind()), kindOrder(b.getKind()));
            return k != 0 ? k : Integer.compare(a.getScore(), b.getScore());
        });
        return list;
    }

    /** 精确取某一条（类型 + 分值），查阅页"直达"用 */
    public SodCriteria criteriaAt(Long versionId, String kind, Integer score) {
        if (kind == null || kind.isBlank() || score == null) {
            throw new BizException("SOD_PARAM_REQUIRED", "请同时指定判据类型与分值");
        }
        List<SodCriteria> list = criteria(versionId, kind, score);
        if (list.isEmpty()) {
            throw new BizException("SOD_CRITERIA_NOT_FOUND",
                    "未找到判据：" + kind.toUpperCase() + "=" + score);
        }
        return list.get(0);
    }

    /** 打分纪律 R1~R14 */
    public List<SodRule> rules(Long versionId) {
        Long vid = versionId != null ? getVersion(versionId).getId() : activeVersion().getId();
        return ruleMapper.selectList(new LambdaQueryWrapper<SodRule>()
                .eq(SodRule::getVersionId, vid)
                .orderByAsc(SodRule::getId));
    }

    /**
     * 切换启用版本：同一时刻只有一个启用版本。
     * 历史版本内容只读，切换只改 is_active，不动判据文本。
     */
    @Audit(bizType = "SOD", action = "ACTIVATE", bizIdParam = "versionId")
    @Transactional(rollbackFor = Exception.class)
    public SodVersion activate(Long versionId) {
        SodVersion target = getVersion(versionId);
        AuditContext.bizNo(target.getVersion());
        versionMapper.update(null, new LambdaUpdateWrapper<SodVersion>()
                .ne(SodVersion::getId, versionId)
                .eq(SodVersion::getIsActive, 1)
                .set(SodVersion::getIsActive, 0));
        versionMapper.update(null, new LambdaUpdateWrapper<SodVersion>()
                .eq(SodVersion::getId, versionId)
                .set(SodVersion::getIsActive, 1));
        return getVersion(versionId);
    }

    private int kindOrder(String kind) {
        return switch (kind == null ? "" : kind) {
            case "S" -> 0;
            case "O" -> 1;
            default -> 2;
        };
    }
}
