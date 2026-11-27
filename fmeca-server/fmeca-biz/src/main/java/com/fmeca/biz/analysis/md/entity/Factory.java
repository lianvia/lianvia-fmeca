package com.fmeca.biz.analysis.md.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/** 工厂（md_factory，全局表，不参与 tenant 拦截） */
@Data
@TableName("md_factory")
public class Factory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String factoryCode;

    private String factoryName;

    private String shortName;

    private String contact;

    private String remark;

    private Integer enabled;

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
