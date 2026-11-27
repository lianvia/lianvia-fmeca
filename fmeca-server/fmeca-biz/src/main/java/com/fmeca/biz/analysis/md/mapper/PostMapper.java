package com.fmeca.biz.analysis.md.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.fmeca.biz.analysis.md.entity.Post;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PostMapper extends BaseMapper<Post> {

    /** 按岗位码查询，包含已逻辑删除的行（唯一键不含 deleted，同码重建需复活，M1-04） */
    @Select("SELECT * FROM md_post WHERE post_code = #{postCode} LIMIT 1")
    Post selectByCodeIncludingDeleted(@Param("postCode") String postCode);

    /** 复活软删岗位（避开 @TableLogic 过滤） */
    @Update("UPDATE md_post SET deleted = 0, post_name = #{postName}, sort_no = #{sortNo}, enabled = 1,"
            + " rev = rev + 1, updated_by = #{updatedBy}, updated_at = NOW() WHERE id = #{id}")
    int revive(@Param("id") Long id,
               @Param("postName") String postName,
               @Param("sortNo") Integer sortNo,
               @Param("updatedBy") Long updatedBy);
}
