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
import lombok.Data;

/**
 * StdPm（std_pm）——M4 表 std_pm；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("std_pm")
public class StdPm {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private String docNo;

    private String version;

    /** 标准内保养项序号，同版本内唯一且从 1 连续 */
    private Integer seqNo;

    private Long equipmentId;

    private Long componentId;

    private String fmNo;

    private String rcmNo;

    private String stNo;

    private String taskType;

    private String taskName;

    private String taskContent;

    /** TIME/RUN_HOUR/CYCLE_COUNT/STATE */
    private String triggerType;

    private BigDecimal triggerValue;

    private String triggerUnit;

    /** NONE/SHORT/STOP/LOTO */
    private String stopRequirement;

    private String tools;

    private String processParam;

    private String qualityCheck;

    private String acceptStd;

    private String disposal;

    private Long postId;

    private String safetyReq;

    private String needSop;

    private String sopDocNo;

    private String recordReq;

    private String sourceDoc;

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
