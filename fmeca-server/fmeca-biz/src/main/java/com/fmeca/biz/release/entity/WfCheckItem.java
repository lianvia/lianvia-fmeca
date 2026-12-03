package com.fmeca.biz.release.entity;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.time.LocalDate;
import lombok.Data;

/**
 * WfCheckItem（wf_check_item）——M4 表 wf_check_item；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("wf_check_item")
public class WfCheckItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private Long batchId;

    private Integer itemNo;

    private String itemName;

    private String judgeStd;

    /** TBC/PASS/FAIL/NA */
    private String result;

    private String evidence;

    private Long ownerId;

    private LocalDate checkedDate;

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
