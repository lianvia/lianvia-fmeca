package com.fmeca.biz.analysis.sod.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/** 打分纪律（sod_rule，R1~R14） */
@Data
@TableName("sod_rule")
public class SodRule {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long versionId;

    /** R1~R14 */
    private String ruleNo;

    private String topic;

    /** 适用列：N/O/P/Y/Z/AA/V/U/M/K */
    private String appliesTo;

    private String requirement;

    private String commonError;

    /** FORCE 阻断 / HINT 提示二次确认 / MANUAL 人工 */
    private String enforcement;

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
