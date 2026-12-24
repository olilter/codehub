package com.codehub.security;

/**
 * 仓库级RBAC角色，级别越高权限越大：
 * OWNER 拥有者 > ADMIN 管理员 > DEVELOPER 开发者 > GUEST 访客
 */
public enum RepoRole {
    GUEST(1), DEVELOPER(2), ADMIN(3), OWNER(4);

    private final int level;

    RepoRole(int level) {
        this.level = level;
    }

    public boolean covers(RepoRole required) {
        return this.level >= required.level;
    }
}