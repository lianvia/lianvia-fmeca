package com.fmeca.biz.analysis.md.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 设备部件（md_component，含 factory_id，受租户拦截） */
@Data
@TableName("md_component")
public class Component {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 由租户拦截器自动注入，业务代码无需赋值 */
    private Long factoryId;

    /** CMP-{产线}-{3位}，产线继承所属设备，生成后不再回溯 */
    private String cmpNo;

    private Long equipmentId;

    /** 所属系统（md_system.id），NULL=未挂系统（BOM 拆解） */
    private Long systemId;

    private Long workshopId;

    private String cmpCategory;

    private String functionDesc;

    private String perfStd;

    /** 位号/安装位置，同设备内唯一 */
    private String positionNo;

    private String manufacturer;

    private String modelSpec;

    private Integer quantity;

    /** HIGH/MID/LOW */
    private String criticality;

    private BigDecimal runHours;

    private String specialCond;

    private String sourceDoc;

    private Long confirmedBy;

    private LocalDate confirmedDate;

    private String remark;

    /** DRAFT/CONFIRMED/DISABLED */
    private String status;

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
