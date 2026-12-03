package com.fmeca.biz.standard.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * StdSnapshot（std_snapshot）——M4 表 std_snapshot；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("std_snapshot")
public class StdSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private String docNo;

    private String docType;

    private String version;

    /** 全量字段 + 引用对象快照 + 判据/阈值版本 */
    private String snapshotJson;

    private String criteriaVersion;

    private String thresholdVersion;

    /** sha256(规范化JSON) */
    private String checksum;

    private Long releaseBatchId;

    private Long approvedBy;

    private LocalDateTime approvedAt;

    private LocalDate effectiveDate;

    private String supersededByVersion;

    private LocalDateTime supersededAt;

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
