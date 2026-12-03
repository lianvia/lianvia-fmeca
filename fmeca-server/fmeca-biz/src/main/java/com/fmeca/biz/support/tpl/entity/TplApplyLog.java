package com.fmeca.biz.support.tpl.entity;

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
 * 模板套用记录（tpl_apply_log，V7 预建表，M6-03 启用）。
 *
 * FR-15.6 套用留痕：哪台设备在哪天套用了哪个模板包的哪个版本，
 * generated_json 保存生成的 FM/SP/PT/LUB/PM 编号清单，可回溯。
 */
@Data
@TableName("tpl_apply_log")
public class TplApplyLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 0=全局模板；套用记录落当前厂 */
    private Long factoryId;

    private Long packageId;

    private String tplVersion;

    private Long equipmentId;

    private LocalDateTime appliedAt;

    private Long appliedBy;

    /** 生成的 FM/SP/PT/LUB/PM 编号清单 */
    private String generatedJson;

    /** 未替换占位符数量 */
    private Integer needReplaceCnt;

    /** GENERATED/CONFIRMED/ABANDONED */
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
