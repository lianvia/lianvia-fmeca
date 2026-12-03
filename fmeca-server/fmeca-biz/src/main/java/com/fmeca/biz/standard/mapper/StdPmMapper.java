package com.fmeca.biz.standard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.biz.standard.entity.StdPm;
import org.apache.ibatis.annotations.Mapper;

/** std_pm Mapper（factory_id 由租户拦截器自动注入） */
@Mapper
public interface StdPmMapper extends BaseMapper<StdPm> {
}
