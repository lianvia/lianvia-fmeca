package com.fmeca.biz.standard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.biz.standard.entity.StdLube;
import org.apache.ibatis.annotations.Mapper;

/** std_lube Mapper（factory_id 由租户拦截器自动注入） */
@Mapper
public interface StdLubeMapper extends BaseMapper<StdLube> {
}
