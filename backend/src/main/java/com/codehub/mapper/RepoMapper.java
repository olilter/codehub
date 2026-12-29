package com.codehub.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.codehub.entity.Repo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface RepoMapper extends BaseMapper<Repo> {
    /** 锁仓库行：串行化同仓库 PR/Issue 并发取号，须在事务内调用；排除逻辑删除行 */
    @Select("SELECT id FROM repo WHERE id = #{repoId} AND deleted = 0 FOR UPDATE")
    Long lockForNumber(@Param("repoId") Long repoId);
}
