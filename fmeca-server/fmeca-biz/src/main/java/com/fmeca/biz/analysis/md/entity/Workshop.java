package com.fmeca.biz.analysis.md.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 产线 / 系统 / 工位（md_workshop，含 factory_id，受租户拦截） */
@Data
@TableName("md_workshop")
public class Workshop {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 由租户拦截器自动注入，业务代码无需赋值 */
    private Long factoryId;

    private Long parentId;

    /** 1产线 2系统 3工位 */
    private Integer nodeLevel;

    private String nodeCode;

    private String nodeName;

    private Integer sortNo;

    /** 1启用 0停用（产线停用后其编号序列冻结） */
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

    /** 树形展示用，非数据库列（仅 /md/workshop/tree 返回） */
    @TableField(exist = false)
    private List<Workshop> children;
}
