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
 * WfIssue（wf_issue）——M4 表 wf_issue；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("wf_issue")
public class WfIssue {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private Long batchId;

    private String issueNo;

    private String issueDesc;

    private String impact;

    private Long ownerId;

    /** OPEN/FIXING/CLOSED/RISK_ACCEPTED */
    private String status;

    private String closeEvidence;

    private LocalDate closeDate;

    /** 接受风险批准人 */
    private Long acceptedBy;

    /** 复审日期（到期提醒） */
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
