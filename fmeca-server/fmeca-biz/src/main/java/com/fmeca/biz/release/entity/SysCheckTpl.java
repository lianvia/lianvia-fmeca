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
 * SysCheckTpl（sys_check_tpl）——全局模板表（sys_ 前缀，租户白名单）
 */
@Data
@TableName("sys_check_tpl")
public class SysCheckTpl {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 检查项序号 1~15 */
    private Integer itemNo;

    private String itemName;

    /** 判定标准/通过条件 */
    private String judgeStd;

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
