package com.fmeca.biz.standard.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 巡检路线项（pt_route_item，FR-6.10）。
 *
 * 路线内顺序唯一且连续（uk_route_seq）；引用 INSPECT/PATROL 标准编号（多对多）；
 * equipment_id 冗余便于按设备反查路线。
 */
@Data
@TableName("pt_route_item")
public class PtRouteItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long factoryId;

    private Long routeId;

    private String routeDocNo;

    private String routeVersion;

    /** 路线内顺序，唯一且连续 */
    private Integer seqNo;

    /** 引用 SP-xxx 或 PT-xxx */
    private String stdDocNo;

    /** INSPECT/PATROL */
    private String stdType;

    /** 冗余设备 */
    private Long equipmentId;

    /** 停留/记录/拍照要求 */
    private String dwellNote;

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
