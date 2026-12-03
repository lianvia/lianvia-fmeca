package com.fmeca.biz.standard.entity;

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
 * StdSop（std_sop）——M4 表 std_sop；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("std_sop")
public class StdSop {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    /** SOP-PM-001 */
    private String docNo;

    private String version;

    private String pmDocNo;

    private Long equipmentId;

    private String sopTitle;

    private Long approverId;

    private LocalDate approveDate;

    private String status;

    private Integer isCurrent;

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
