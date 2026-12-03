package com.fmeca.biz.release.entity;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

/**
 * WfReleaseDoc（wf_release_doc）——M4 表 wf_release_doc；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("wf_release_doc")
public class WfReleaseDoc {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private Long batchId;

    private String docNo;

    private String docType;

    private String version;

    private Long snapshotId;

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
