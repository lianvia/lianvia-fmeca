package com.fmeca.biz.standard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.biz.standard.entity.StdDoc;
import org.apache.ibatis.annotations.Mapper;

/** std_doc Mapper（factory_id 由租户拦截器自动注入） */
@Mapper
public interface StdDocMapper extends BaseMapper<StdDoc> {
}
