package com.fmeca.biz.analysis.fm.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/** S/O/D 评分记录（fm_score，M2-01）：每次打分一条，含判据版本 */
@Data
@TableName("fm_score")
public class FmScore {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private Long fmId;

    /** 1首次 2复评 */
    private Integer scoreRound;

    private Long scorerId;

    private Integer s;

    private Integer o;

    private Integer d;

    private String basis;

    private String criteriaVersion;

    /** 差异≥3分时的讨论结论 */
    private String discussion;

    private LocalDateTime scoredAt;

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
