package com.codehub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codehub.common.BizException;
import com.codehub.config.CodeHubProperties;
import com.codehub.entity.Repo;
import com.codehub.entity.RepoMember;
import com.codehub.entity.User;
import com.codehub.mapper.RepoMapper;
import com.codehub.mapper.RepoMemberMapper;
import com.codehub.mapper.UserMapper;
import com.codehub.security.PermissionService;
import com.codehub.security.RepoRole;
import com.codehub.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheBuilder;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.lib.*;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 仓库管理：JGit初始化服务器端裸仓库 + MySQL元数据 + 仓库级成员授权。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RepoService {
    private final RepoMapper repoMapper;
    private final RepoMemberMapper memberMapper;
    private final UserMapper userMapper;
    private final CodeHubProperties props;
    private final PermissionService permissionService;
    private final AuthService authService;
    private final GitBrowseService browseService;

    private static final Pattern REPO_NAME = Pattern.compile("^[a-zA-Z0-9][a-zA-Z0-9._-]{0,99}$");

    @Transactional
    public Map<String, Object> create(String name, String description, boolean isPublic, boolean initReadme) {
        if (!REPO_NAME.matcher(name).matches()) {
            throw new BizException(400, "仓库名只能包含字母/数字/._-，且以字母数字开头");
        }
        Long userId = UserContext.userId();
        String diskPath = userId + "/" + name + ".git";

        // 先写数据库再建磁盘目录：插入失败不留孤儿目录，同名可继续重建
        Repo repo = new Repo();
        repo.setName(name);
        repo.setOwnerId(userId);
        repo.setDescription(description);
        repo.setVisibility(isPublic ? 1 : 0);
        repo.setDefaultBranch("master");
        repo.setDiskPath(diskPath);
        try {
            repoMapper.insert(repo);
        } catch (DuplicateKeyException e) {
            throw new BizException(400, "同名仓库已存在");
        }

        RepoMember owner = new RepoMember();
        owner.setRepoId(repo.getId());
        owner.setUserId(userId);
        owner.setRole(RepoRole.OWNER.name());
        memberMapper.insert(owner);

        // JGit 初始化裸仓库；失败清理半成品目录并抛异常回滚数据库
        File dir = new File(props.getRepoRoot(), diskPath);
        if (dir.exists()) {
            // 极端情况（进程崩溃残留）：归档让位，不阻塞重建
            if (!dir.renameTo(new File(props.getRepoRoot(), diskPath + ".orphan-" + System.currentTimeMillis()))) {
                throw new BizException(409, "仓库目录残留且无法归档，请联系管理员处理");
            }
        }
        try (Repository repository = new FileRepositoryBuilder().setGitDir(dir).setBare().build()) {
            repository.create(true);
            if (initReadme) {
                initFirstCommit(repository, name, description);
            }
        } catch (IOException e) {
            deleteRecursively(dir);
            log.error("初始化Git裸仓库失败 repo={}", diskPath, e);
            throw new BizException(500, "初始化Git仓库失败，请重试");
        }
        // 不返回 diskPath 等服务器内部路径
        Map<String, Object> result = detailMap(repo);
        result.put("myRole", RepoRole.OWNER.name());
        return result;
    }

    private static void deleteRecursively(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) for (File c : children) deleteRecursively(c);
        }
        if (!f.delete()) f.deleteOnExit();
    }

    /** 用内存DirCache构造README初始提交，使新仓库可直接浏览 */
    private void initFirstCommit(Repository repository, String name, String description) throws IOException {
        String content = "# " + name + "\n\n" + (description == null ? "" : description + "\n");
        try (ObjectInserter inserter = repository.newObjectInserter()) {
            ObjectId blobId = inserter.insert(Constants.OBJ_BLOB, content.getBytes(StandardCharsets.UTF_8));
            DirCache dc = DirCache.newInCore();
            DirCacheBuilder builder = dc.builder();
            DirCacheEntry entry = new DirCacheEntry("README.md");
            entry.setFileMode(FileMode.REGULAR_FILE);
            entry.setObjectId(blobId);
            builder.add(entry);
            builder.finish();
            ObjectId treeId = dc.writeTree(inserter);

            User user = userMapper.selectById(UserContext.userId());
            String email = user == null || user.getEmail() == null || user.getEmail().isBlank()
                    ? (user == null ? "unknown" : user.getUsername()) + "@codehub.local" : user.getEmail();
            PersonIdent ident = new PersonIdent(user == null ? "CodeHub" : user.getNickname(), email);
            CommitBuilder cb = new CommitBuilder();
            cb.setTreeId(treeId);
            cb.setAuthor(ident);
            cb.setCommitter(ident);
            cb.setMessage("Initial commit");
            ObjectId commitId = inserter.insert(cb);
            inserter.flush();

            RefUpdate ru = repository.updateRef(Constants.R_HEADS + "master");
            ru.setNewObjectId(commitId);
            if (ru.update() != RefUpdate.Result.NEW) {
                throw new IOException("创建初始提交失败");
            }
        }
    }

    /** 我参与的仓库 + 公开仓库 */
    public List<Map<String, Object>> listAccessible(String keyword) {
        Long userId = UserContext.userId();
        List<RepoMember> memberships = userId == null ? List.of()
                : memberMapper.selectList(Wrappers.<RepoMember>lambdaQuery().eq(RepoMember::getUserId, userId));
        List<Long> memberRepoIds = memberships.stream().map(RepoMember::getRepoId).toList();
        Map<Long, String> roleMap = new HashMap<>();
        memberships.forEach(m -> roleMap.put(m.getRepoId(), m.getRole()));

        var query = Wrappers.<Repo>lambdaQuery();
        if (keyword != null && !keyword.isBlank()) {
            query.like(Repo::getName, keyword.trim());
        }
        query.and(q -> {
            q.eq(Repo::getVisibility, 1);
            if (!memberRepoIds.isEmpty()) {
                q.or().in(Repo::getId, memberRepoIds);
            }
        });
        query.orderByDesc(Repo::getUpdatedAt);
        List<Repo> repos = repoMapper.selectList(query);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Repo r : repos) {
            Map<String, Object> item = detailMap(r);
            item.put("myRole", roleMap.getOrDefault(r.getId(), r.getVisibility() == 1 ? "GUEST" : null));
            result.add(item);
        }
        return result;
    }

    public Map<String, Object> detail(Long repoId) {
        Repo repo = permissionService.check(repoId, RepoRole.GUEST);
        Map<String, Object> item = detailMap(repo);
        RepoRole role = permissionService.resolveRole(UserContext.userId(), repo);
        item.put("myRole", role == null ? null : role.name());
        return item;
    }

    private Map<String, Object> detailMap(Repo r) {
        User owner = authService.getById(r.getOwnerId());
        Map<String, Object> m = new HashMap<>();
        m.put("id", r.getId());
        m.put("name", r.getName());
        m.put("ownerId", r.getOwnerId());
        m.put("ownerName", owner == null ? "?" : owner.getUsername());
        m.put("ownerNickname", owner == null ? "?" : owner.getNickname());
        m.put("description", r.getDescription());
        m.put("visibility", r.getVisibility());
        m.put("defaultBranch", r.getDefaultBranch());
        m.put("createdAt", r.getCreatedAt());
        m.put("updatedAt", r.getUpdatedAt());
        m.put("memberCount", memberMapper.selectCount(Wrappers.<RepoMember>lambdaQuery().eq(RepoMember::getRepoId, r.getId())));
        return m;
    }

    @Transactional
    public void update(Long repoId, String description, Integer visibility, String defaultBranch) {
        Repo repo = permissionService.check(repoId, RepoRole.ADMIN);
        boolean changeBranch = defaultBranch != null && !defaultBranch.isBlank()
                && !defaultBranch.equals(repo.getDefaultBranch());
        if (description != null) repo.setDescription(description);
        if (visibility != null && (visibility == 0 || visibility == 1)) repo.setVisibility(visibility);
        if (changeBranch) repo.setDefaultBranch(defaultBranch);
        repoMapper.updateById(repo);
        // Git HEAD 同步放在库更新之后：同步失败抛异常回滚事务，避免"库里改了、clone 没变"
        if (changeBranch) {
            browseService.changeDefaultBranch(repo, defaultBranch);
        }
    }

    @Transactional
    public void delete(Long repoId) {
        Repo repo = permissionService.check(repoId, RepoRole.OWNER);
        // deleted=id：同名仓库多次删除不会撞 uk_owner_name(owner_id,name,deleted)
        repoMapper.update(null, Wrappers.<Repo>lambdaUpdate()
                .eq(Repo::getId, repoId).setSql("deleted = id"));
        // 目录归档改名放在事务提交后：回滚时磁盘路径保持不变，不会出现"库里有、磁盘没了"
        String diskPath = repo.getDiskPath();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                File dir = new File(props.getRepoRoot(), diskPath);
                File archived = new File(props.getRepoRoot(), diskPath + ".deleted-" + repoId);
                if (dir.exists() && !dir.renameTo(archived)) {
                    log.warn("仓库目录归档失败 repoId={}，不影响删除结果，可稍后手动处理", repoId);
                }
            }
        });
    }

    // ---------- 成员管理 ----------

    public List<Map<String, Object>> listMembers(Long repoId) {
        permissionService.check(repoId, RepoRole.GUEST);
        List<RepoMember> members = memberMapper.selectList(
                Wrappers.<RepoMember>lambdaQuery().eq(RepoMember::getRepoId, repoId));
        List<Map<String, Object>> result = new ArrayList<>();
        for (RepoMember m : members) {
            User u = authService.getById(m.getUserId());
            if (u == null) continue;
            Map<String, Object> item = new HashMap<>(authService.userInfo(u));
            item.put("role", m.getRole());
            item.put("memberId", m.getId());
            item.put("joinedAt", m.getCreatedAt());
            result.add(item);
        }
        return result;
    }

    @Transactional
    public void addMember(Long repoId, String username, String role) {
        permissionService.check(repoId, RepoRole.ADMIN);
        RepoRole target = parseAssignableRole(role);
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, username));
        if (user == null) {
            throw new BizException(404, "用户不存在: " + username);
        }
        RepoMember existing = memberMapper.selectOne(Wrappers.<RepoMember>lambdaQuery()
                .eq(RepoMember::getRepoId, repoId).eq(RepoMember::getUserId, user.getId()));
        if (existing != null) {
            throw new BizException(400, "该用户已是仓库成员");
        }
        RepoMember m = new RepoMember();
        m.setRepoId(repoId);
        m.setUserId(user.getId());
        m.setRole(target.name());
        memberMapper.insert(m);
    }

    @Transactional
    public void updateMemberRole(Long repoId, Long userId, String role) {
        permissionService.check(repoId, RepoRole.ADMIN);
        RepoRole target = parseAssignableRole(role);
        RepoMember m = memberMapper.selectOne(Wrappers.<RepoMember>lambdaQuery()
                .eq(RepoMember::getRepoId, repoId).eq(RepoMember::getUserId, userId));
        if (m == null) {
            throw new BizException(404, "成员不存在");
        }
        if (RepoRole.OWNER.name().equals(m.getRole())) {
            throw new BizException(400, "不能修改拥有者角色");
        }
        m.setRole(target.name());
        memberMapper.updateById(m);
    }

    @Transactional
    public void removeMember(Long repoId, Long userId) {
        permissionService.check(repoId, RepoRole.ADMIN);
        RepoMember m = memberMapper.selectOne(Wrappers.<RepoMember>lambdaQuery()
                .eq(RepoMember::getRepoId, repoId).eq(RepoMember::getUserId, userId));
        if (m == null) {
            throw new BizException(404, "成员不存在");
        }
        if (RepoRole.OWNER.name().equals(m.getRole())) {
            throw new BizException(400, "不能移除拥有者");
        }
        memberMapper.deleteById(m.getId());
    }

    private RepoRole parseAssignableRole(String role) {
        RepoRole target;
        try {
            target = RepoRole.valueOf(role);
        } catch (IllegalArgumentException e) {
            throw new BizException(400, "非法角色: " + role);
        }
        if (target == RepoRole.OWNER) {
            throw new BizException(400, "不能授予拥有者角色");
        }
        return target;
    }
}