package com.fmeca.biz.analysis.fm.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 功能与 FMEA（fm_record，M2-01）。
 *
 * rpn / retest_rpn 是 MySQL STORED 生成列：实体只读，
 * 必须标 insert/update NEVER，否则写入时 MySQL 报错。
 */
@Data
@TableName("fm_record")
public class FmRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 由租户拦截器自动注入 */
    private Long factoryId;

    /** FM-{3位}，由编号服务生成，不允许人工指定 */
    private String fmNo;

    private Long equipmentId;

    private Long componentId;

    private String functionDesc;

    private String perfStd;

    private String functionFailure;

    private String failureMode;

    private String failureCause;

    private String localEffect;

    private String finalEffect;

    /** Y/N/TBC */
    private String severeConsequence;

    private String prevention;

    private String detection;

    private Integer s;

    private Integer o;

    private Integer d;

    /** 生成列 s*o*d，任一分值为空则为 NULL */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Integer rpn;

    /** EXTREME/HIGH/MEDIUM/LOW，应用层计算；置空时也要写回 NULL */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String riskLevel;

    /** Y/N，应用层计算 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String needRcm;

    /** URGENT/PLAN/EVAL/ROUTINE，应用层计算 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String actionPriority;

    /** S≥9 或后果=是 → 1，应用层计算 */
    private Integer highSeverity;

    private String scoreBasis;

    /** LEDGER/PEER/VENDOR/EXPERT */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String oEvidence;

    /** 显式命名，避免 Jackson 把 getOEvidence 推导成 oevidence（与前端契约不一致） */
    @JsonProperty("oEvidence")
    public String getOEvidence() {
        return oEvidence;
    }

    @JsonProperty("oEvidence")
    public void setOEvidence(String oEvidence) {
        this.oEvidence = oEvidence;
    }

    private String measure;

    /** S/O/D/COMBO */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String measureTarget;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer targetScore;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long deptId;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate planDate;

    /** 复评分：允许清空（清空后降低率一并置空） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer retestS;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer retestO;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer retestD;

    /** 生成列 retest_s*retest_o*retest_d */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private Integer retestRpn;

    /** 风险降低率 1 - retest_rpn/rpn，应用层计算 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal reduceRate;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate measureVerifiedDate;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String conclusion;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String rcmNo;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String criteriaVersion;

    /** 待复核：已批准记录再修改置 1，审批通过清零（M3 影响分析用） */
    private Integer reviewRequired;

    /** 退回理由（PENDING→RETURNED 时填写） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String returnReason;

    /** DRAFT/PENDING/APPROVED/RETURNED/DISABLED */
    private String status;

    @Version
    private Integer rev;

    @TableLogic(value = "0", delval = "1")
    private Integer deleted;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT)
    private Long createdBy;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
