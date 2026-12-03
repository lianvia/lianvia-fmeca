package com.fmeca.biz.standard.entity;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

/**
 * StdPatrol（std_patrol）——M4 表 std_patrol；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("std_patrol")
public class StdPatrol {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private String docNo;

    private String version;

    /** 标准内检查项序号，同版本内唯一且从 1 连续 */
    private Integer seqNo;

    private Long equipmentId;

    private Long componentId;

    private String fmNo;

    private String rcmNo;

    private String stNo;

    private String itemName;

    /** 测点/传感器 */
    private String measurePoint;

    private String method;

    private String runCondition;

    private String cycleDesc;

    private Long postId;

    private BigDecimal normalLow;

    private BigDecimal normalHigh;

    private BigDecimal warnValue;

    private BigDecimal stopValue;

    private String unit;

    private String trendJudge;

    private String disposal;

    private String recordReq;

    private String sourceDoc;

    private String verifyMetric;

    private Long approverId;

    private LocalDate approveDate;

    private String status;

    private Integer isCurrent;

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
