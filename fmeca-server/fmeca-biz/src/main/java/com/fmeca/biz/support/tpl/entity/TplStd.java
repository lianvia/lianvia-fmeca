package com.fmeca.biz.support.tpl.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模板标准项（tpl_std，M1-06）——四类标准（点检/巡检/润滑/保养）的公共子集。
 * 文本字段支持 {{变量}} 占位符，套用时用 PlaceholderUtils 替换并列出未替换项。
 */
@Data
@TableName("tpl_std")
public class TplStd {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private Long packageId;

    private Integer seqNo;

    /** INSPECT/PATROL/LUBE/PM */
    private String stdType;

    private String itemName;

    private String method;

    /** 合格判定文本，支持 {{变量}} */
    private String judgeText;

    private BigDecimal lowerLimit;

    private BigDecimal upperLimit;

    private String unit;

    /** 周期建议，如“每班”“每2000h” */
    private String cycleHint;

    /** 责任岗位建议 */
    private String postHint;

    private String disposal;

    private String recordReq;

    @Version
    private Integer rev;

    @TableLogic(value = "0", delval = "1")
    private Integer deleted;

    private Long createdBy;

    private LocalDateTime createdAt;

    private Long updatedBy;

    private LocalDateTime updatedAt;
}
