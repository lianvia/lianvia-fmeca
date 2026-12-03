package com.fmeca.biz.standard.entity;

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
 * StdSopStep（std_sop_step）——M4 表 std_sop_step；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("std_sop_step")
public class StdSopStep {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private Long sopId;

    private String docNo;

    private String version;

    private Integer stepNo;

    private String preparation;

    private String activity;

    private String keyPoint;

    /** 工艺参数（须带单位与允差） */
    private String processParam;

    private String tools;

    private String qualityCheck;

    private String acceptStd;

    private String disposal;

    private String safetyNote;

    private String recordReq;

    private Long postId;

    private String refDrawing;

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
