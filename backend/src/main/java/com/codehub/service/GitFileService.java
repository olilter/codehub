package com.codehub.service;

import com.codehub.common.BizException;
import com.codehub.dto.BrowseDtos.CommitInfo;
import com.codehub.entity.Repo;
import com.codehub.entity.User;
import com.codehub.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheEditor;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.lib.*;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 网页端文件写入：把「上传/新建/编辑/删除」直接落成一次真实 Git 提交。
 * 服务端是裸仓库没有工作区，因此沿用建仓时的思路——在内存 DirCache 上改索引、
 * 写树、造提交，再用 RefUpdate 期望旧值推进分支，避免并发覆盖。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GitFileService {
    private final GitBrowseService browseService;
    private final AuthService authService;

    // 与 HTTP multipart 上限对齐：5 文件 × 10MB ≤ 55MB 总请求上限
    private static final int MAX_FILES = 5;
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;

    /** content 为 null 且 delete=true 表示删除该路径 */
    public record FileChange(String path, byte[] content, boolean delete) {}

    public CommitInfo commit(Repo repo, String branch, String message, List<FileChange> changes) {
        if (branch == null || !Repository.isValidRefName(Constants.R_HEADS + branch)) {
            throw new BizException(400, "非法分支名: " + branch);
        }
        if (message == null || message.isBlank()) {
            throw new BizException(400, "请填写提交说明");
        }
        if (changes == null || changes.isEmpty()) {
            throw new BizException(400, "没有需要提交的改动");
        }
        if (changes.size() > MAX_FILES) {
            throw new BizException(400, "单次最多提交 " + MAX_FILES + " 个文件");
        }
        for (FileChange c : changes) {
            if (!c.delete() && c.content() != null && c.content().length > MAX_FILE_SIZE) {
                throw new BizException(400, "单个文件不能超过 10MB: " + c.path());
            }
        }
        // 同批次内互斥路径检查：既加 a 又加 a/b 会让 writeTree 直接失败
        List<String> batchPaths = new java.util.ArrayList<>();
        for (FileChange c : changes) {
            String norm = browseService.normalizePath(c.path());
            for (String other : batchPaths) {
                if (!c.delete() && (norm.equals(other) == false
                        && (other.startsWith(norm + "/") || norm.startsWith(other + "/")))) {
                    throw new BizException(400, "本次提交内路径冲突: " + norm + " 与 " + other);
                }
            }
            batchPaths.add(norm);
        }

        String refName = Constants.R_HEADS + branch;
        try (Repository repository = browseService.open(repo)) {
            Ref head = repository.exactRef(refName);
            // 空仓库允许在默认分支上产生首次提交，其余分支必须已存在
            if (head == null && !branch.equals(repo.getDefaultBranch())) {
                throw new BizException(404, "分支不存在: " + branch);
            }
            ObjectId parentId = head == null ? null : head.getObjectId();

            try (ObjectInserter inserter = repository.newObjectInserter();
                 ObjectReader reader = repository.newObjectReader();
                 RevWalk rw = new RevWalk(repository)) {
                RevCommit parent = parentId == null ? null : rw.parseCommit(parentId);
                DirCache dc = parent == null
                        ? DirCache.newInCore()
                        : DirCache.read(reader, parent.getTree().getId());

                DirCacheEditor editor = dc.editor();
                for (FileChange change : changes) {
                    String path = browseService.normalizePath(change.path());
                    if (path.isEmpty()) {
                        throw new BizException(400, "文件路径不能为空");
                    }
                    if (change.delete()) {
                        if (dc.getEntry(path) == null) {
                            throw new BizException(404, "文件不存在: " + path);
                        }
                        editor.add(new DirCacheEditor.DeletePath(path));
                    } else {
                        checkPathConflict(dc, path);
                        ObjectId blobId = inserter.insert(Constants.OBJ_BLOB,
                                change.content() == null ? new byte[0] : change.content());
                        editor.add(new DirCacheEditor.PathEdit(path) {
                            @Override
                            public void apply(DirCacheEntry entry) {
                                entry.setFileMode(FileMode.REGULAR_FILE);
                                entry.setObjectId(blobId);
                            }
                        });
                    }
                }
                editor.finish();
                ObjectId treeId = dc.writeTree(inserter);
                if (parent != null && treeId.equals(parent.getTree().getId())) {
                    throw new BizException(400, "文件内容没有变化，无需提交");
                }

                PersonIdent ident = currentIdent();
                CommitBuilder cb = new CommitBuilder();
                cb.setTreeId(treeId);
                if (parent != null) {
                    cb.setParentId(parent.getId());
                }
                cb.setAuthor(ident);
                cb.setCommitter(ident);
                cb.setEncoding(StandardCharsets.UTF_8);
                cb.setMessage(message.trim());
                ObjectId commitId = inserter.insert(cb);
                inserter.flush();

                RefUpdate ru = repository.updateRef(refName);
                ru.setNewObjectId(commitId);
                ru.setExpectedOldObjectId(parentId == null ? ObjectId.zeroId() : parentId);
                ru.setRefLogMessage("web commit", false);
                RefUpdate.Result result = ru.update();
                if (result != RefUpdate.Result.NEW && result != RefUpdate.Result.FAST_FORWARD) {
                    throw new BizException(409, "分支已被他人更新，请刷新后重试");
                }
                return browseService.toCommitInfo(rw.parseCommit(commitId));
            }
        } catch (IOException e) {
            log.error("网页提交失败 repoId={} branch={}", repo.getId(), branch, e);
            throw new BizException(500, "提交失败，请重试");
        }
    }

    /** 提交者身份取平台账号，与 Git HTTP 推送的署名保持一致 */
    private PersonIdent currentIdent() {
        User user = authService.getById(UserContext.userId());
        if (user == null) {
            throw new BizException(401, "用户不存在或已注销");
        }
        String email = user.getEmail() == null || user.getEmail().isBlank()
                ? user.getUsername() + "@codehub.local" : user.getEmail();
        return new PersonIdent(user.getNickname(), email);
    }

    /** 文件与目录不能同名同路径，否则写树时会破坏 Git 树结构 */
    private void checkPathConflict(DirCache dc, String path) {
        String dirPrefix = path + "/";
        for (int i = 0; i < dc.getEntryCount(); i++) {
            String existing = dc.getEntry(i).getPathString();
            if (existing.startsWith(dirPrefix)) {
                throw new BizException(400, "已存在同名目录，无法作为文件提交: " + path);
            }
            if (path.startsWith(existing + "/")) {
                throw new BizException(400, "路径中的 " + existing + " 是文件，不能作为目录");
            }
        }
    }
}