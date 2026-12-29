package com.codehub.service;

import com.codehub.common.BizException;
import com.codehub.config.CodeHubProperties;
import com.codehub.dto.BrowseDtos.*;
import com.codehub.entity.Repo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.lib.*;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevObject;
import org.eclipse.jgit.revwalk.RevSort;
import org.eclipse.jgit.revwalk.RevTag;
import org.eclipse.jgit.revwalk.RevTree;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.PathFilter;
import org.eclipse.jgit.util.RawParseUtils;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;

/**
 * JGit 代码浏览服务：解析Git对象模型（blob/tree/commit/tag），
 * 提供文件树、文件内容、提交历史、分支与标签管理。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GitBrowseService {
    private final CodeHubProperties props;

    public Repository open(Repo repo) {
        try {
            File dir = props.resolveRepoDir(repo.getDiskPath());
            return new RepositoryBuilder().setGitDir(dir).setMustExist(true).build();
        } catch (BizException e) {
            throw e;
        } catch (IOException e) {
            log.error("打开Git仓库失败 repoId={} path={}", repo.getId(), repo.getDiskPath(), e);
            throw new BizException(500, "仓库数据不可用，请联系管理员");
        }
    }

    public ObjectId resolveCommit(Repository repository, String ref) {
        try {
            ObjectId id = repository.resolve(ref + "^{commit}");
            if (id == null) {
                throw new BizException(404, "引用不存在: " + ref);
            }
            return id;
        } catch (IOException e) {
            log.error("解析引用失败 ref={}", ref, e);
            throw new BizException(400, "引用格式非法或无法解析: " + ref);
        }
    }

    /** 按分支+路径浏览文件树 */
    public List<TreeEntry> listTree(Repo repo, String ref, String path) {
        try (Repository repository = open(repo)) {
            ObjectId head = repository.resolve(ref + "^{commit}");
            if (head == null) {
                return List.of(); // 空仓库
            }
            try (RevWalk rw = new RevWalk(repository)) {
                RevTree rootTree = rw.parseCommit(head).getTree();
                String dirPath = normalizePath(path);
                RevTree dirTree = rootTree;
                if (!dirPath.isEmpty()) {
                    try (TreeWalk tw = TreeWalk.forPath(repository, dirPath, rootTree)) {
                        if (tw == null || tw.getFileMode(0) != FileMode.TREE) {
                            throw new BizException(404, "目录不存在: " + dirPath);
                        }
                        dirTree = rw.parseTree(tw.getObjectId(0));
                    }
                }
                List<TreeEntry> entries = new ArrayList<>();
                try (TreeWalk tw = new TreeWalk(repository)) {
                    tw.addTree(dirTree);
                    tw.setRecursive(false);
                    while (tw.next()) {
                        boolean isDir = tw.getFileMode(0) == FileMode.TREE;
                        String entryPath = dirPath.isEmpty() ? tw.getNameString() : dirPath + "/" + tw.getNameString();
                        long size = isDir ? 0 : repository.open(tw.getObjectId(0)).getSize();
                        entries.add(new TreeEntry(tw.getNameString(), entryPath, isDir ? "dir" : "file", size));
                    }
                }
                entries.sort(Comparator.comparing((TreeEntry e) -> e.type().equals("file"))
                        .thenComparing(TreeEntry::name));
                return entries;
            }
        } catch (IOException e) {
            log.error("Git 操作异常", e);
            throw new BizException(500, "读取文件树失败，请重试");
        }
    }

    /** 文件内容预览，二进制文件返回base64 */
    public BlobContent getBlob(Repo repo, String ref, String path) {
        String filePath = normalizePath(path);
        if (filePath.isEmpty()) {
            throw new BizException(400, "文件路径不能为空");
        }
        try (Repository repository = open(repo)) {
            ObjectId head = resolveCommit(repository, ref);
            try (RevWalk rw = new RevWalk(repository)) {
                RevTree tree = rw.parseCommit(head).getTree();
                try (TreeWalk tw = TreeWalk.forPath(repository, filePath, tree)) {
                    if (tw == null || tw.getFileMode(0) == FileMode.TREE) {
                        throw new BizException(404, "文件不存在: " + filePath);
                    }
                    ObjectLoader loader = repository.open(tw.getObjectId(0));
                    if (loader.getSize() > 2 * 1024 * 1024) {
                        throw new BizException(400, "文件超过 2MB，暂不支持在线预览，请 clone 到本地查看");
                    }
                    byte[] bytes = loader.getBytes(2 * 1024 * 1024);
                    if (org.eclipse.jgit.diff.RawText.isBinary(bytes)) {
                        return new BlobContent(filePath, loader.getSize(), true,
                                Base64.getEncoder().encodeToString(bytes), "base64");
                    }
                    return new BlobContent(filePath, loader.getSize(), false,
                            new String(bytes, StandardCharsets.UTF_8), "utf-8");
                }
            }
        } catch (IOException e) {
            log.error("Git 操作异常", e);
            throw new BizException(500, "读取文件失败，请重试");
        }
    }

    /** 提交历史分页读取（多取一条判断是否还有下一页） */
    public List<CommitInfo> listCommits(Repo repo, String ref, int page, int size) {
        try (Repository repository = open(repo)) {
            ObjectId head = repository.resolve(ref + "^{commit}");
            if (head == null) {
                return List.of();
            }
            List<CommitInfo> result = new ArrayList<>();
            try (RevWalk rw = new RevWalk(repository)) {
                rw.markStart(rw.parseCommit(head));
                rw.sort(RevSort.COMMIT_TIME_DESC);
                int skip = (page - 1) * size;
                int taken = 0;
                for (RevCommit c : rw) {
                    if (skip-- > 0) continue;
                    if (taken++ >= size) break;
                    result.add(toCommitInfo(c));
                }
            }
            return result;
        } catch (IOException e) {
            log.error("读取提交历史失败 repoId={} ref={}", repo.getId(), ref, e);
            throw new BizException(500, "读取提交历史失败，请重试");
        }
    }

    public CommitInfo getCommit(Repo repo, String sha) {
        try (Repository repository = open(repo); RevWalk rw = new RevWalk(repository)) {
            return toCommitInfo(rw.parseCommit(ObjectId.fromString(sha)));
        } catch (IOException | IllegalArgumentException e) {
            throw new BizException(404, "提交不存在: " + sha);
        }
    }

    /** 提交图谱：从所有分支与标签头出发遍历全仓库历史，供前端绘制提交树 */
    public CommitGraph listGraph(Repo repo, int limit) {
        List<CommitInfo> commits = new ArrayList<>();
        boolean truncated = false;
        try (Repository repository = open(repo); RevWalk rw = new RevWalk(repository)) {
            List<ObjectId> starts = new ArrayList<>();
            for (Ref ref : repository.getRefDatabase().getRefsByPrefix(Constants.R_HEADS)) {
                starts.add(ref.getObjectId());
            }
            for (Ref ref : repository.getRefDatabase().getRefsByPrefix(Constants.R_TAGS)) {
                starts.add(ref.getPeeledObjectId() != null ? ref.getPeeledObjectId() : ref.getObjectId());
            }
            for (ObjectId id : starts) {
                RevObject obj = rw.parseAny(id);
                while (obj instanceof RevTag tag) {
                    obj = rw.parseAny(tag.getObject().getId());
                }
                if (obj instanceof RevCommit c) {
                    rw.markStart(c);
                }
            }
            rw.sort(RevSort.TOPO);
            rw.sort(RevSort.COMMIT_TIME_DESC);
            int taken = 0;
            for (RevCommit c : rw) {
                if (taken++ >= limit) {
                    truncated = true;
                    break;
                }
                commits.add(toCommitInfo(c));
            }
        } catch (IOException e) {
            log.error("Git 操作异常", e);
            throw new BizException(500, "读取提交图谱失败，请重试");
        }
        return new CommitGraph(commits, listBranches(repo), listTags(repo), truncated);
    }

    public List<BranchInfo> listBranches(Repo repo) {
        try (Repository repository = open(repo)) {
            List<BranchInfo> list = new ArrayList<>();
            for (Ref ref : repository.getRefDatabase().getRefsByPrefix(Constants.R_HEADS)) {
                String name = ref.getName().substring(Constants.R_HEADS.length());
                list.add(new BranchInfo(name, ref.getObjectId().name(), name.equals(repo.getDefaultBranch())));
            }
            list.sort(Comparator.comparing(BranchInfo::name));
            return list;
        } catch (IOException e) {
            log.error("Git 操作异常", e);
            throw new BizException(500, "读取分支失败，请重试");
        }
    }

    public void createBranch(Repo repo, String name, String fromRef) {
        validateRefName(name);
        try (Repository repository = open(repo)) {
            ObjectId from = resolveCommit(repository, fromRef == null || fromRef.isBlank() ? repo.getDefaultBranch() : fromRef);
            if (repository.exactRef(Constants.R_HEADS + name) != null) {
                throw new BizException(400, "分支已存在: " + name);
            }
            RefUpdate ru = repository.updateRef(Constants.R_HEADS + name);
            ru.setNewObjectId(from);
            RefUpdate.Result r = ru.update();
            if (r != RefUpdate.Result.NEW) {
                throw new BizException(500, "创建分支失败: " + r);
            }
        } catch (IOException e) {
            log.error("Git 操作异常", e);
            throw new BizException(500, "创建分支失败，请重试");
        }
    }

    /** 切换默认分支：校验分支存在，并把裸仓库 HEAD 指过去（clone 检出随之改变） */
    public void changeDefaultBranch(Repo repo, String branch) {
        validateRefName(branch);
        try (Repository repository = open(repo)) {
            if (repository.exactRef(Constants.R_HEADS + branch) == null) {
                throw new BizException(400, "分支不存在: " + branch);
            }
            RefUpdate ru = repository.updateRef(Constants.HEAD);
            RefUpdate.Result r = ru.link(Constants.R_HEADS + branch);
            // 白名单：仅明确成功状态放行，其余（含 NOT_ATTEMPTED/IO_FAILURE/ERROR）一律失败
            if (r != RefUpdate.Result.NEW && r != RefUpdate.Result.FORCED
                    && r != RefUpdate.Result.NO_CHANGE) {
                throw new BizException(500, "切换默认分支失败");
            }
        } catch (IOException e) {
            log.error("切换默认分支失败 repoId={} branch={}", repo.getId(), branch, e);
            throw new BizException(500, "切换默认分支失败，请重试");
        }
    }

    public void deleteBranch(Repo repo, String name) {
        if (name.equals(repo.getDefaultBranch())) {
            throw new BizException(400, "不能删除默认分支");
        }
        try (Repository repository = open(repo)) {
            RefUpdate ru = repository.updateRef(Constants.R_HEADS + name);
            ru.setForceUpdate(true);
            RefUpdate.Result r = ru.delete();
            if (r != RefUpdate.Result.FORCED) {
                throw new BizException(404, "分支不存在: " + name);
            }
        } catch (IOException e) {
            log.error("Git 操作异常", e);
            throw new BizException(500, "删除分支失败，请重试");
        }
    }

    public List<TagInfo> listTags(Repo repo) {
        try (Repository repository = open(repo); RevWalk rw = new RevWalk(repository)) {
            List<TagInfo> list = new ArrayList<>();
            for (Ref ref : repository.getRefDatabase().getRefsByPrefix(Constants.R_TAGS)) {
                String name = ref.getName().substring(Constants.R_TAGS.length());
                ObjectId target = ref.getPeeledObjectId() != null ? ref.getPeeledObjectId() : ref.getObjectId();
                String message = null;
                var obj = rw.parseAny(ref.getObjectId());
                if (obj instanceof org.eclipse.jgit.revwalk.RevTag tag) {
                    message = tag.getFullMessage();
                    target = tag.getObject().getId();
                }
                list.add(new TagInfo(name, target.name(), message));
            }
            list.sort(Comparator.comparing(TagInfo::name));
            return list;
        } catch (IOException e) {
            log.error("Git 操作异常", e);
            throw new BizException(500, "读取标签失败，请重试");
        }
    }

    public void createTag(Repo repo, String name, String fromRef) {
        validateRefName(name);
        try (Repository repository = open(repo)) {
            ObjectId from = resolveCommit(repository, fromRef == null || fromRef.isBlank() ? repo.getDefaultBranch() : fromRef);
            if (repository.exactRef(Constants.R_TAGS + name) != null) {
                throw new BizException(400, "标签已存在: " + name);
            }
            RefUpdate ru = repository.updateRef(Constants.R_TAGS + name);
            ru.setNewObjectId(from);
            if (ru.update() != RefUpdate.Result.NEW) {
                throw new BizException(500, "创建标签失败");
            }
        } catch (IOException e) {
            log.error("Git 操作异常", e);
            throw new BizException(500, "创建标签失败，请重试");
        }
    }

    public void deleteTag(Repo repo, String name) {
        try (Repository repository = open(repo)) {
            RefUpdate ru = repository.updateRef(Constants.R_TAGS + name);
            ru.setForceUpdate(true);
            if (ru.delete() != RefUpdate.Result.FORCED) {
                throw new BizException(404, "标签不存在: " + name);
            }
        } catch (IOException e) {
            log.error("Git 操作异常", e);
            throw new BizException(500, "删除标签失败，请重试");
        }
    }

    public CommitInfo toCommitInfo(RevCommit c) {
        var author = c.getAuthorIdent();
        List<String> parents = new ArrayList<>();
        for (RevCommit p : c.getParents()) {
            parents.add(p.name());
        }
        String full = c.getFullMessage();
        String shortMsg = c.getShortMessage();
        return new CommitInfo(c.name(), c.name().substring(0, 7), full, shortMsg,
                author.getName(), author.getEmailAddress(),
                author.getWhen().getTime(), parents);
    }

    private void validateRefName(String name) {
        if (name == null || !Repository.isValidRefName(Constants.R_HEADS + name)) {
            throw new BizException(400, "非法名称: " + name);
        }
    }

    public String normalizePath(String path) {
        if (path == null) return "";
        String p = path.replace('\\', '/').trim();
        if (p.indexOf('\0') >= 0) {
            throw new BizException(400, "非法路径");
        }
        while (p.startsWith("/")) p = p.substring(1);
        while (p.endsWith("/")) p = p.substring(0, p.length() - 1);
        if (p.isEmpty()) return "";
        // 按段校验：拒绝空段/./..，但允许 foo..bar 这类合法文件名
        for (String seg : p.split("/", -1)) {
            if (seg.isEmpty() || seg.equals(".") || seg.equals("..")) {
                throw new BizException(400, "非法路径");
            }
        }
        return p;
    }
}