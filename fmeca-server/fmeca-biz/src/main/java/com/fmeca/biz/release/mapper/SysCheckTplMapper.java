package com.fmeca.biz.release.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.biz.release.entity.SysCheckTpl;
import org.apache.ibatis.annotations.Mapper;

/** sys_check_tpl Mapper（factory_id 由租户拦截器自动注入） */
@Mapper
public interface SysCheckTplMapper extends BaseMapper<SysCheckTpl> {
}
