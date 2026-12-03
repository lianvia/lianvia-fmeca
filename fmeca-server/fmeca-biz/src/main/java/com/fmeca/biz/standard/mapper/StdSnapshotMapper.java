package com.fmeca.biz.standard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.biz.standard.entity.StdSnapshot;
import org.apache.ibatis.annotations.Mapper;

/** std_snapshot Mapper（factory_id 由租户拦截器自动注入） */
@Mapper
public interface StdSnapshotMapper extends BaseMapper<StdSnapshot> {
}
