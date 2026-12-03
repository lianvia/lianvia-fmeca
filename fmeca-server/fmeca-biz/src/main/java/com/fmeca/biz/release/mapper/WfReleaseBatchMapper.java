package com.fmeca.biz.release.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.biz.release.entity.WfReleaseBatch;
import org.apache.ibatis.annotations.Mapper;

/** wf_release_batch Mapper（factory_id 由租户拦截器自动注入） */
@Mapper
public interface WfReleaseBatchMapper extends BaseMapper<WfReleaseBatch> {
}
