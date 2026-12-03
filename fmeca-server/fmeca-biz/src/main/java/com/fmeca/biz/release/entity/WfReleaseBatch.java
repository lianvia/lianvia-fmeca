package com.fmeca.biz.release.entity;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.time.LocalDate;
import lombok.Data;

/**
 * WfReleaseBatch（wf_release_batch）——M4 表 wf_release_batch；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("wf_release_batch")
public class WfReleaseBatch {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private String batchNo;

    private String batchName;

    /** 设备范围 */
    private String scopeJson;

    /** 12项统计快照 */
    private String statsJson;

    /** DRAFT/SIGNING/APPROVING/RELEASED/RETURNED */
    private String status;

    /** PENDING/RELEASED/RETURNED/VOID */
    private String conclusion;

    private String conclusionNote;

    private Long finalApproverId;

    private LocalDate approveDate;

    private String controlledLocation;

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
