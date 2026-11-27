package com.fmeca.biz.analysis.md.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.biz.analysis.md.entity.Workshop;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface WorkshopMapper extends BaseMapper<Workshop> {

    /**
     * 按编码查询，包含已逻辑删除的行（M1-01）。
     * 唯一键 uk_ws_code 不含 deleted，删除后同码重建会撞唯一键，
     * 因此建节点前先查一次：命中软删行则复活，不新增。
     * 自定义 SQL 不会被 @TableLogic 过滤，但仍会被租户拦截器追加 factory_id。
     */
    @Select("SELECT * FROM md_workshop WHERE node_code = #{nodeCode} LIMIT 1")
    Workshop selectByCodeIncludingDeleted(@Param("nodeCode") String nodeCode);

    /** 复活软删节点：改回未删除并覆盖为新属性（避开 @TableLogic 过滤） */
    @Update("UPDATE md_workshop SET deleted = 0, parent_id = #{parentId}, node_level = #{nodeLevel},"
            + " node_name = #{nodeName}, sort_no = #{sortNo}, enabled = 1, rev = rev + 1,"
            + " updated_by = #{updatedBy}, updated_at = NOW() WHERE id = #{id}")
    int revive(@Param("id") Long id,
               @Param("parentId") Long parentId,
               @Param("nodeLevel") Integer nodeLevel,
               @Param("nodeName") String nodeName,
               @Param("sortNo") Integer sortNo,
               @Param("updatedBy") Long updatedBy);
}
