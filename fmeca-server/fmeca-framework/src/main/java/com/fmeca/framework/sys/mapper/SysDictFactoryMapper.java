package com.fmeca.framework.sys.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.framework.sys.domain.SysDictFactory;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SysDictFactoryMapper extends BaseMapper<SysDictFactory> {

    /**
     * 按业务唯一键查（包含已逻辑删除的行）。
     * 唯一键 uk_dict_factory 不含 deleted，被逻辑删除的行仍占用该键，
     * 因此新增前必须先看"含已删除"的结果，避免再次插入撞唯一键。
     */
    @Select("SELECT * FROM sys_dict_factory "
            + "WHERE factory_id = #{factoryId} AND dict_type = #{dictType} AND item_value = #{itemValue} "
            + "LIMIT 1")
    SysDictFactory selectIncludingDeleted(@Param("factoryId") Long factoryId,
                                          @Param("dictType") String dictType,
                                          @Param("itemValue") String itemValue);

    /** 新增或复活（唯一键冲突时改为更新，并把 deleted 置回 0） */
    @Insert("INSERT INTO sys_dict_factory"
            + "(factory_id, dict_type, item_value, item_label, sort_no, enabled, remark, rev, deleted, "
            + " created_by, created_at, updated_by, updated_at) "
            + "VALUES(#{factoryId}, #{dictType}, #{itemValue}, #{itemLabel}, #{sortNo}, #{enabled}, #{remark}, "
            + " 0, 0, #{operatorId}, NOW(), #{operatorId}, NOW()) "
            + "ON DUPLICATE KEY UPDATE "
            + " item_label = VALUES(item_label), sort_no = VALUES(sort_no), enabled = VALUES(enabled), "
            + " remark = VALUES(remark), deleted = 0, rev = rev + 1, "
            + " updated_by = VALUES(updated_by), updated_at = NOW()")
    int upsert(@Param("factoryId") Long factoryId,
               @Param("dictType") String dictType,
               @Param("itemValue") String itemValue,
               @Param("itemLabel") String itemLabel,
               @Param("sortNo") Integer sortNo,
               @Param("enabled") Integer enabled,
               @Param("remark") String remark,
               @Param("operatorId") Long operatorId);
}
