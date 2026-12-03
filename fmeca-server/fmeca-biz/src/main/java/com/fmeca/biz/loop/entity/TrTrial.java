package com.fmeca.biz.loop.entity;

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
 * 试运行与数据记录（tr_trial，FR-9，21 列语义）。
 *
 * record_type 七类：PILOT/FAULT/TREND/FALSE_ALARM/MISS/MANHOUR/CYCLE_REVIEW；
 * hit_flag 1=命中 0=未命中（命中率统计的聚合依据，FR-9.2）；
 * writeback_conclusion 含"不达标"时触发回写引导（FR-9.4）。
 */
@Data
@TableName("tr_trial")
public class TrTrial {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    /** TR-001 */
    private String recordNo;

    private Long equipmentId;

    private String fmNo;
    private String rcmNo;
    private String stNo;
    private String docNo;

    private String recordType;

    private LocalDate recordDate;

    private BigDecimal runHours;

    private String conditionDesc;

    private String phenomenon;

    private BigDecimal measureValue;
    private String measureUnit;

    private String warnLeadTime;
    private String faultImpact;
    private String rootCause;
    private String actionTaken;

    /** 1=命中 0=未命中（PILOT/FAULT 等有效） */
    private Integer hitFlag;

    private BigDecimal manHours;
    private BigDecimal cost;

    private String sourceRef;

    private Long reviewerId;

    private String writebackConclusion;

    private LocalDate reviewDate;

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
