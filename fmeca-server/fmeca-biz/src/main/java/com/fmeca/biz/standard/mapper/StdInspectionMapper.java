package com.fmeca.biz.standard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.biz.standard.entity.StdInspection;
import org.apache.ibatis.annotations.Mapper;

/** std_inspection Mapper（factory_id 由租户拦截器自动注入） */
@Mapper
public interface StdInspectionMapper extends BaseMapper<StdInspection> {
}
