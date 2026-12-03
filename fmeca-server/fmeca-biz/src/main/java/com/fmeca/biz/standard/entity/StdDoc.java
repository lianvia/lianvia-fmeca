package com.fmeca.biz.standard.entity;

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
 * StdDoc（std_doc）——M4 表 std_doc；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("std_doc")
public class StdDoc {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    /** SP-001/PT-001/LUB-001/PM-001 */
    private String docNo;

    /** INSPECT/PATROL/LUBE/PM/SOP/ROUTE（路线也按受控文档发布） */
    private String docType;

    private Long equipmentId;

    private Long componentId;

    private String title;

    private String currentVersion;

    /** DRAFT/PENDING/PUBLISHED/RETURNED/OBSOLETE */
    private String status;

    private LocalDate effectiveDate;

    private Long ownerPostId;

    /** 最后一次发布批次 */
    private Long releasedInBatch;

    /** 被哪个新文档取代 */
    private String supersededBy;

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
