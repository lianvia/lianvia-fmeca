package com.fmeca.biz.analysis.md.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 设备系统层（md_system，BOM 拆解，评审 v3.0 UI 设计）。
 *
 * 设备 → 系统 → 部件：系统是 BOM 拆解的中间层；
 * tpl_key 非空表示由内置系统模板创建（添加时自动关联推荐元件并带出默认 FMEA）。
 */
@Data
@TableName("md_system")
public class MdSystem {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 由租户拦截器自动注入 */
    private Long factoryId;

    private Long equipmentId;

    /** 如：传动系统 */
    private String sysName;

    /** 内置系统模板键（drive/ctrl/detect/air），NULL=自定义 */
    private String tplKey;

    private Integer sortNo;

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
