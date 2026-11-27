package com.fmeca.framework.factory;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 用户可访问工厂（sys_user_factory，属 sys_* 全局表，不受租户拦截） */
@Mapper
public interface SysUserFactoryMapper {

    @Select("SELECT factory_id FROM sys_user_factory WHERE user_id = #{userId}")
    List<Long> selectFactoryIds(@Param("userId") Long userId);

    @Select("SELECT COUNT(1) FROM sys_user_factory WHERE user_id = #{userId} AND factory_id = #{factoryId}")
    int countGrant(@Param("userId") Long userId, @Param("factoryId") Long factoryId);
}
