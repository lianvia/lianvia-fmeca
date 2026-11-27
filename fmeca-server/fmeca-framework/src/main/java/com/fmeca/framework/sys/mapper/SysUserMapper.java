package com.fmeca.framework.sys.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.framework.sys.domain.SysUser;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}
