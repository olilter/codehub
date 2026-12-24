package com.codehub.security;

import com.codehub.common.BizException;
import com.codehub.entity.Repo;
import com.codehub.entity.RepoMember;
import com.codehub.mapper.RepoMapper;
import com.codehub.mapper.RepoMemberMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 仓库级RBAC核心：角色解析与统一鉴权。
 * 公开仓库对所有人授予 GUEST 只读角色；私有仓库仅成员可访问。
 */
@Service
@RequiredArgsConstructor
public class PermissionService {
    private final RepoMapper repoMapper;
    private final RepoMemberMapper memberMapper;

    public Repo getRepoOrThrow(Long repoId) {
        Repo repo = repoMapper.selectById(repoId);
        if (repo == null) {
            throw new BizException(404, "仓库不存在");
        }
        return repo;
    }

    /** 返回用户在仓库中的有效角色，无任何访问权返回 null */
    public RepoRole resolveRole(Long userId, Repo repo) {
        if (userId != null) {
            RepoMember m = memberMapper.selectOne(Wrappers.<RepoMember>lambdaQuery()
                    .eq(RepoMember::getRepoId, repo.getId())
                    .eq(RepoMember::getUserId, userId));
            if (m != null) {
                return RepoRole.valueOf(m.getRole());
            }
        }
        return repo.getVisibility() == 1 ? RepoRole.GUEST : null;
    }

    public Repo check(Long repoId, RepoRole required) {
        Repo repo = getRepoOrThrow(repoId);
        RepoRole role = resolveRole(UserContext.userId(), repo);
        if (role == null || !role.covers(required)) {
            // 私有仓库对无权用户隐藏存在性
            if (role == null && repo.getVisibility() == 0) {
                throw new BizException(404, "仓库不存在");
            }
            throw new BizException(403, "权限不足，需要 " + required + " 及以上角色");
        }
        return repo;
    }
}