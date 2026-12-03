package com.fmeca.biz.standard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.biz.standard.entity.StdPatrol;
import org.apache.ibatis.annotations.Mapper;

/** std_patrol Mapper（factory_id 由租户拦截器自动注入） */
@Mapper
public interface StdPatrolMapper extends BaseMapper<StdPatrol> {
}
