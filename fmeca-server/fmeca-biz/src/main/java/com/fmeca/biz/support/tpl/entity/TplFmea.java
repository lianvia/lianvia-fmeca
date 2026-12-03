package com.fmeca.biz.support.tpl.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.fasterxml.jackson.annotation.JsonProperty;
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

    /** 现有预防措施（元件库种子必填，套用时带入 fm_record） */
    private String prevention;

    /** 现有探测措施（元件库种子必填；D<9 时不得为"无"） */
    private String detection;

    /** O 取证来源 LEDGER/PEER/VENDOR/EXPERT */
    private String oEvidence;

    /** 显式命名，避免 Jackson 把 getOEvidence 推导成 oevidence（与前端契约不一致） */
    @JsonProperty("oEvidence")
    public String getOEvidence() {
        return oEvidence;
    }

    @JsonProperty("oEvidence")
    public void setOEvidence(String oEvidence) {
        this.oEvidence = oEvidence;
    }

    private Integer suggestS;

    private Integer suggestO;

    private Integer suggestD;

    private String recStrategy;

    /** 评分提示（取证来源建议） */
    private String scoreHint;

    /** 内置 RCM 决策 JSON（7 步结构化默认答案，M3-06；仅默认值，现场必须复核） */
    private String rcmDecisionJson;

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
