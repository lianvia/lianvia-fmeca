package com.fmeca.biz.release.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * WfApproval（wf_approval）——M4 表 wf_approval；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("wf_approval")
public class WfApproval {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private Long batchId;

    private Integer seqNo;

    /** EQUIP/MAINTAIN/PRODUCTION/PROCESS/QUALITY/SAFETY/FINAL（6 专业会签 + 最终批准） */
    private String discipline;

    private Long approverId;

    private String opinion;

    /** TBC/PASS/PASS_COND/REJECT/NA */
    private String result;

    private LocalDateTime decidedAt;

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
