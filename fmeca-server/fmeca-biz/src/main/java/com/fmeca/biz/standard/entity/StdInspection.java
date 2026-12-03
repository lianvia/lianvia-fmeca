package com.fmeca.biz.standard.entity;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;

/**
 * StdInspection（std_inspection）——M4 表 std_inspection；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("std_inspection")
public class StdInspection {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private String docNo;

    private String version;

    /** 标准内检查项序号，同版本内唯一且从 1 连续 */
    private Integer seqNo;

    private Long equipmentId;

    private Long componentId;

    private String fmNo;

    private String rcmNo;

    private String stNo;

    /** 检查项目 */
    private String itemName;

    /** 检查方法/工具 */
    private String method;

    /** 测量位置 */
    private String measurePos;

    /** 检查时机 */
    private String timing;

    /** 频次/周期 */
    private String cycleDesc;

    private Long postId;

    /** NUMERIC/QUALITATIVE */
    private String judgeType;

    private BigDecimal lowerLimit;

    private BigDecimal upperLimit;

    private String unit;

    /** 合格标准/限值描述 */
    private String judgeText;

    /** 异常值/现象 */
    private String abnormal;

    /** 异常处置/升级（含时限） */
    private String disposal;

    private String recordReq;

    private String safetyNote;

    /** 标准来源/版本 */
    private String sourceDoc;

    private String verifyMetric;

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
