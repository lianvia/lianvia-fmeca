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
 * StdLube（std_lube）——M4 表 std_lube；DDL 见 docs/02 §4.3/§4.4。
 */
@Data
@TableName("std_lube")
public class StdLube {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private String docNo;

    private String version;

    /** 标准内润滑点序号，同版本内唯一且从 1 连续 */
    private Integer seqNo;

    private Long equipmentId;

    private Long componentId;

    /** LUBE/NO_OIL/MAINT_FREE/TBC */
    private String lubeAttr;

    /** GREASE/OIL/OIL_BATH/SPLASH/CENTRAL/OTHER */
    private String lubeMethod;

    private String lubePoint;

    private String oilType;

    private String oilBrand;

    private String oilSpec;

    private BigDecimal firstFill;

    private String refillCycle;

    private BigDecimal refillQty;

    private String refillUnit;

    private String refillMethod;

    private String oilLevelStd;

    private String changeCycle;

    private BigDecimal changeQty;

    private String changeMethod;

    private Long ownerId;

    private String checkConfirm;

    private String disposal;

    private String recordReq;

    private String wasteDisposal;

    private String sourceDoc;

    private String fmNo;

    private String rcmNo;

    private String stNo;

    private String verifyMetric;

    private Long approverId;

    private LocalDate approveDate;

    /** COMPLETE/PARTIAL/TBC（应用层算） */
    private String completeness;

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
