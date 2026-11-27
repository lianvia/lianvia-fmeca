package com.fmeca.framework.audit;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 取用户角色标识，用于审计记录"当次角色" */
@Mapper
public interface AuditRoleMapper {

    @Select("SELECT r.role_key FROM sys_role r "
            + "JOIN sys_user_role ur ON ur.role_id = r.role_id "
            + "WHERE ur.user_id = #{userId} AND r.del_flag = '0' AND r.status = '0'")
    List<String> selectRoleKeys(@Param("userId") Long userId);
}
