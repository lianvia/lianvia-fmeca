package com.fmeca.biz.analysis.md.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 设备档案（md_equipment，含 factory_id，受租户拦截） */
@Data
@TableName("md_equipment")
public class Equipment {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 由租户拦截器自动注入，业务代码无需赋值 */
    private Long factoryId;

    /** EQ-{产线}-{3位}，由编号服务生成，不允许人工编辑 */
    private String eqNo;

    private String eqName;

    private String manufacturer;

    private String modelSpec;

    private String serialNo;

    private String location;

    /** 所属工位（md_workshop.node_level=3） */
    private Long workshopId;

    private String functionDesc;

    private String perfStd;

    /** HIGH/MID/LOW */
    private String criticality;

    private BigDecimal runHours;

    /** METER/MANUAL/EVENT */
    private String runSource;

    private String loadCondition;

    private String envCondition;

    private String consequenceDesc;

    private String sourceDoc;

    private LocalDate walkthroughDate;

    private String team;

    private Long preparedBy;

    private String docVersion;

    private LocalDate preparedDate;

    private LocalDate reviewDate;

    /** 投运日期，不允许为空（新设备 O≠1 校验输入） */
    private LocalDate commissionDate;

    private String eamEqNo;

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
