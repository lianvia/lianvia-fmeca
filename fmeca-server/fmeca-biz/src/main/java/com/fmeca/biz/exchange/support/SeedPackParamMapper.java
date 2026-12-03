package com.fmeca.biz.exchange.support;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

/**
 * 种子包专用 sys_param 读写（M5-05）。
 * sys_param 无实体类（框架只有 ParamFacade 值读取），这里按 Map 行读写全局行。
 */
@Mapper
public interface SeedPackParamMapper {

    @Select("SELECT param_key AS paramKey, param_value AS paramValue, version, "
            + "DATE_FORMAT(effective_date, '%Y-%m-%d') AS effectiveDate, remark "
            + "FROM sys_param WHERE factory_id = 0 AND deleted = 0 ORDER BY param_key")
    List<Map<String, Object>> listGlobal();

    @Select("SELECT COUNT(*) FROM sys_param WHERE factory_id = 0 AND param_key = #{key} AND deleted = 0")
    int countByKey(String key);

    @Select("SELECT param_key AS paramKey, param_value AS paramValue, version, "
            + "DATE_FORMAT(effective_date, '%Y-%m-%d') AS effectiveDate, remark FROM sys_param "
            + "WHERE factory_id = 0 AND param_key = #{key} AND deleted = 0")
    Map<String, Object> findByKey(String key);

    @Insert("INSERT INTO sys_param (factory_id, param_key, param_value, version, effective_date, remark, deleted, created_by, updated_by) "
            + "VALUES (0, #{k}, #{v}, '1.0', '2026-01-01', #{r}, 0, 0, 0)")
    void insertRow(String k, String v, String r);

    @Update("UPDATE sys_param SET param_value = #{v}, remark = #{r}, updated_by = 0 "
            + "WHERE factory_id = 0 AND param_key = #{k} AND deleted = 0")
    void updateRow(String k, String v, String r);
}
