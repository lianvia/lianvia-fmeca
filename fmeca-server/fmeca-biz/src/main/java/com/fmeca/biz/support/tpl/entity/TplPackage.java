package com.fmeca.biz.support.tpl.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 模板包（tpl_package，M1-06）。
 *
 * factory_id=0 表示全局共享模板；tpl_* 不参与租户拦截，查询时由业务代码显式带上工厂条件。
 */
@Data
@TableName("tpl_package")
public class TplPackage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private String tplNo;

    private String tplName;

    /** 设备类别，如“减速机” */
    private String eqCategory;

    /** 设备型号；空=通用 */
    private String eqModel;

    private String version;

    /** DRAFT/PUBLISHED/DISABLED */
    private String status;

    /** INDUSTRY/VENDOR/SELF */
    private String sourceType;

    private String sourceDoc;

    private Long approvedBy;

    private LocalDate approveDate;

    /** 失效模式条数（种子/维护时同步） */
    private Integer itemFmeaCnt;

    /** 标准项条数（种子/维护时同步） */
    private Integer itemStdCnt;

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

    // ---------- 详情聚合（不入库） ----------

    @TableField(exist = false)
    private List<TplFmea> fmeaList;

    @TableField(exist = false)
    private List<TplStd> stdList;

    @TableField(exist = false)
    private List<TplSop> sopList;
}
