package com.fmeca.biz.analysis.sod.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** SOD 判据库版本（sod_version，全局表 factory_id=0） */
@Data
@TableName("sod_version")
public class SodVersion {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 0=全局 */
    private Long factoryId;

    /** SOD-1.0 */
    private String version;

    private LocalDate effectiveDate;

    private Long approvedBy;

    private String changeNote;

    /** 1=当前启用版本 */
    private Integer isActive;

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
