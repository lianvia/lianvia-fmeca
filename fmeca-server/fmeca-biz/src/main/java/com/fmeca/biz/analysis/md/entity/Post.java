package com.fmeca.biz.analysis.md.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/** 责任岗位（md_post，含 factory_id，受租户拦截） */
@Data
@TableName("md_post")
public class Post {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 由租户拦截器自动注入，业务代码无需赋值 */
    private Long factoryId;

    /** 岗位码，厂内唯一 */
    private String postCode;

    private String postName;

    private Integer sortNo;

    /** 1启用 0停用；停用后下拉不再出现，历史数据仍可按码显示名称 */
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
