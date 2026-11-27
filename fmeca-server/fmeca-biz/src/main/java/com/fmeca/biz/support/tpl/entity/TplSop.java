package com.fmeca.biz.support.tpl.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/** 模板 SOP 步骤（tpl_sop，M1-06） */
@Data
@TableName("tpl_sop")
public class TplSop {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private Long packageId;

    /** 模板内 SOP 编号（对应 PM 任务） */
    private String tplSopNo;

    private Integer stepNo;

    private String activity;

    private String keyPoint;

    private String processParam;

    private String acceptStd;

    private String safetyNote;

    @Version
    private Integer rev;

    @TableLogic(value = "0", delval = "1")
    private Integer deleted;

    private Long createdBy;

    private LocalDateTime createdAt;

    private Long updatedBy;

    private LocalDateTime updatedAt;
}
