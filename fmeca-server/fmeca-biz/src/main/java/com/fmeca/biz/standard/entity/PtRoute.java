package com.fmeca.biz.standard.entity;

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

/**
 * 巡检路线（pt_route，FR-6.9，每版本一行独立受控）。
 *
 * doc_type=ROUTE 的受控文档：DRAFT→PENDING→PUBLISHED→RETURNED/OBSOLETE 同标准状态机；
 * 发布后改顺序需走修订（FR-6.11）；is_current 标当前版本行。
 */
@Data
@TableName("pt_route")
public class PtRoute {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    /** RT-001 */
    private String docNo;

    private String version;

    private String routeName;

    /** 区域/装置 */
    private String area;

    /** 班次 */
    private String shiftCode;

    /** 责任岗位 */
    private Long postId;

    /** 预计工时(分钟) */
    private Integer estMinutes;

    /** 覆盖设备范围说明 */
    private String scopeDesc;

    /** 检查点数量（冗余） */
    private Integer itemCount;

    private String status;

    /** 1=当前版本行 */
    private Integer isCurrent;

    private LocalDate effectiveDate;

    private Long approverId;

    private LocalDate approveDate;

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
