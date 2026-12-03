package com.fmeca.biz.analysis.rcm.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 策略与周期（rcm_strategy，M3-02）——一条 RCM 可派生多条策略，DDL 见 02 §4.2。
 * cycle_unit 固定 10 项（ck_st_unit）；cycle_value > 0（ck_st_cycle）；
 * warn_window_enough=N 时不可提交评审（FR-5.4）。
 */
@Data
@TableName("rcm_strategy")
public class RcmStrategy {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    /** ST-001 */
    private String stNo;

    private Long rcmId;

    private String rcmNo;

    private String fmNo;

    private Long equipmentId;

    /** STATE_MON/PERIODIC_INSPECT/PERIODIC_RESTORE/PERIODIC_REPLACE/FUNCTION_TEST/LUBE/MODIFY/RUN_TO_FAIL */
    private String taskType;

    private String taskName;

    private String targetPoint;

    /** Y/N/VFY */
    private String applicable;

    private String effectiveBasis;

    /** SHIFT/DAY/WEEK/MONTH/QUARTER/YEAR/RUN_HOUR/CYCLE_COUNT/EVENT/STATE */
    private String cycleUnit;

    private BigDecimal cycleValue;

    /** 计量来源：RUN_HOUR/CYCLE_COUNT/EVENT/STATE 必填（FR-5.2） */
    private String meterSource;

    /** 当前累计值 */
    private BigDecimal meterValue;

    private String cycleBasis;

    private String pfInterval;

    /** Y/N/VFY；N 不可提交 */
    private String warnWindowEnough;

    private BigDecimal pilotCycle;

    private String verifyMetric;

    private String verifyTarget;

    private String verifyResult;

    private BigDecimal adjustedCycle;

    private Long postId;

    private Long approverId;

    private LocalDate approveDate;

    private String status;

    private String remark;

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
