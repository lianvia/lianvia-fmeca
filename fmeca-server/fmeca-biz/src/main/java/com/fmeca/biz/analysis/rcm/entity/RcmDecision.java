package com.fmeca.biz.analysis.rcm.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * RCM 决策（rcm_decision，M3-02）——30 列方法纪律，DDL 见 02 §4.2。
 * 一条 FMEA 失效模式对应一条 RCM（uk_rcm_fm）；状态复用 DocStateMachine。
 * final_strategy 固定 9 项（ck_rcm_strategy）：
 * STATE_MON/PERIODIC_INSPECT/PERIODIC_RESTORE/PERIODIC_REPLACE/HIDDEN_TEST/
 * RUN_TO_FAIL(模板"故障后维修")/DESIGN_CHANGE/COMBO/TO_REVIEW。
 */
@Data
@TableName("rcm_decision")
public class RcmDecision {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private String rcmNo;

    private Long fmId;

    private String fmNo;

    private Long equipmentId;

    private Long componentId;

    /** 功能/性能标准快照 */
    private String funcStdSnapshot;

    private String failureModeSnapshot;

    /** HIDDEN/SAFETY/ENV/OPS/QUALITY/NON_OPS/COMBO */
    private String consequenceType;

    /** Y/N/TBC */
    private String safetyEnvConsequence;

    /** Y/N/TBC；=Y 时要求 D≥8 且必须功能测试 */
    private String hiddenFunction;

    private String detectableSign;

    /** P-F 间隔（含单位） */
    private String pfInterval;

    private String pfBasis;

    /** Y/N/VFY */
    private String stateTaskApplicable;

    private String stateTaskDesc;

    /** Y/N/VFY */
    private String restoreTaskApplicable;

    private String restoreTaskDesc;

    /** Y/N/VFY */
    private String replaceTaskApplicable;

    private String replaceTaskDesc;

    private String hiddenTestReq;

    /** 无适用主动任务时的处置 */
    private String noTaskDisposal;

    /** 9 项策略字典之一 */
    private String finalStrategy;

    private String strategyBasis;

    /** 下游任务编号，回填 */
    private String taskNos;

    /** 初始周期/触发条件 */
    private String initCycle;

    private String cycleBasis;

    private String verifyMetric;

    private String reviewResult;

    private Long reviewerId;

    private LocalDate reviewDate;

    private String status;

    @Version
    private Integer rev;

    @TableLogic(value = "0", delval = "1")
    private Integer deleted;

    @TableField(fill = FieldFill.INSERT)
    private Long createdBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updatedBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
