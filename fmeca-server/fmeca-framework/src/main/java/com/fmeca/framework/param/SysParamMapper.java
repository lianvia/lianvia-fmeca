package com.fmeca.framework.param;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 业务参数读取（sys_param 属全局表，不受工厂拦截） */
@Mapper
public interface SysParamMapper {

    /**
     * 工厂级优先、回退全局（factory_id=0）。
     */
    @Select("SELECT param_value FROM sys_param "
            + "WHERE param_key = #{paramKey} AND deleted = 0 AND factory_id IN (0, #{factoryId}) "
            + "ORDER BY factory_id DESC LIMIT 1")
    String selectValue(@Param("paramKey") String paramKey, @Param("factoryId") Long factoryId);
}
