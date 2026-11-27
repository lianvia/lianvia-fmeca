package com.fmeca.biz.support.tpl.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 模板失效模式（tpl_fmea，M1-06）。
 * 建议 S/O/D 仅为参考值，套用生成 FMEA 后必须逐行重新取证复核。
 */
@Data
@TableName("tpl_fmea")
public class TplFmea {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private Long packageId;

    private Integer seqNo;

    private String functionDesc;

    private String perfStd;

    private String functionFailure;

    private String failureMode;

    private String failureCause;

    private String localEffect;

    private String finalEffect;

    /** 是否安全/环境后果：Y/N/TBC */
    private String severeConsequence;

    private Integer suggestS;

    private Integer suggestO;

    private Integer suggestD;

    private String recStrategy;

    /** 评分提示（取证来源建议） */
    private String scoreHint;

    @Version
    private Integer rev;

    @TableLogic(value = "0", delval = "1")
    private Integer deleted;

    private Long createdBy;

    private LocalDateTime createdAt;

    private Long updatedBy;

    private LocalDateTime updatedAt;
}
