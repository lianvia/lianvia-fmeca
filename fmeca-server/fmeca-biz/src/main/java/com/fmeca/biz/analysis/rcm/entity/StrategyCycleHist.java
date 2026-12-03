package com.fmeca.biz.analysis.rcm.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 周期变更历史（strategy_cycle_hist，M3-02）——周期调整留痕（FR-5.6）。
 * 每次 cycle_value 变更记一条：原周期→新周期→单位→理由→来源，DDL 见 02 §4.2。
 */
@Data
@TableName("strategy_cycle_hist")
public class StrategyCycleHist {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private Long strategyId;

    private BigDecimal oldCycle;

    private BigDecimal newCycle;

    private String cycleUnit;

    private String reason;

    /** PILOT/TRIAL/REVIEW/MANUAL */
    private String source;

    private Long changedBy;

    private LocalDateTime changedAt;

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
