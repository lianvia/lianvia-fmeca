package com.fmeca.biz.analysis.sod.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/** S/O/D 判据（sod_criteria，30 条 × 版本） */
@Data
@TableName("sod_criteria")
public class SodCriteria {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long versionId;

    /** S 严重度 / O 发生度 / D 探测度 */
    private String kind;

    /** 1~10 */
    private Integer score;

    private String levelName;

    /** 处置要求（O 为定量参考，D 为 P-F 间隔关系） */
    private String actionReq;

    /** 判定标准 */
    private String criteria;

    /** 典型设备场景 */
    private String example;

    /** 取证要求 */
    private String evidenceReq;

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
