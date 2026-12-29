package com.codehub.controller;

import com.codehub.aspect.OpLog;
import com.codehub.common.BizException;
import com.codehub.common.Result;
import com.codehub.dto.BrowseDtos.*;
import com.codehub.dto.DiffDtos.DiffResult;
import com.codehub.dto.Requests.CreateBranchReq;
import com.codehub.dto.Requests.CreateTagReq;
import com.codehub.entity.Repo;
import com.codehub.security.Anonymous;
import com.codehub.security.PermissionService;
import com.codehub.security.RepoRole;
import com.codehub.security.RequireRepoRole;
import com.codehub.service.GitBrowseService;
import com.codehub.service.GitDiffService;
import com.codehub.service.GitFileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** 代码浏览与版本控制接口 */
@RestController
@RequestMapping("/api/repos/{repoId}/code")
@RequiredArgsConstructor
public class CodeController {
    private final GitBrowseService browseService;
    private final GitDiffService diffService;
    private final GitFileService fileService;
    private final PermissionService permissionService;

    @Anonymous
    @GetMapping("/tree")
    @RequireRepoRole(RepoRole.GUEST)
    public Result<List<TreeEntry>> tree(@PathVariable Long repoId,
                                        @RequestParam(required = false) String ref,
                                        @RequestParam(required = false, defaultValue = "") String path) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        String r = ref == null || ref.isBlank() ? repo.getDefaultBranch() : ref;
        return Result.ok(browseService.listTree(repo, r, path));
    }

    @Anonymous
    @GetMapping("/blob")
    @RequireRepoRole(RepoRole.GUEST)
    public Result<BlobContent> blob(@PathVariable Long repoId,
                                    @RequestParam(required = false) String ref,
                                    @RequestParam String path) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        String r = ref == null || ref.isBlank() ? repo.getDefaultBranch() : ref;
        return Result.ok(browseService.getBlob(repo, r, path));
    }

    @Anonymous
    @GetMapping("/commits")
    @RequireRepoRole(RepoRole.GUEST)
    public Result<List<CommitInfo>> commits(@PathVariable Long repoId,
                                            @RequestParam(required = false) String ref,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        String r = ref == null || ref.isBlank() ? repo.getDefaultBranch() : ref;
        return Result.ok(browseService.listCommits(repo, r, Math.max(1, page), Math.max(1, Math.min(size, 100))));
    }

    @Anonymous
    @GetMapping("/commits/{sha}")
    @RequireRepoRole(RepoRole.GUEST)
    public Result<CommitInfo> commitDetail(@PathVariable Long repoId, @PathVariable String sha) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        return Result.ok(browseService.getCommit(repo, sha));
    }

    @Anonymous
    @GetMapping("/graph")
    @RequireRepoRole(RepoRole.GUEST)
    public Result<CommitGraph> graph(@PathVariable Long repoId,
                                     @RequestParam(defaultValue = "200") int limit) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        return Result.ok(browseService.listGraph(repo, Math.max(20, Math.min(limit, 500))));
    }

    @Anonymous
    @GetMapping("/commits/{sha}/diff")
    @RequireRepoRole(RepoRole.GUEST)
    public Result<DiffResult> commitDiff(@PathVariable Long repoId, @PathVariable String sha) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        return Result.ok(diffService.diffCommit(repo, sha));
    }

    @Anonymous
    @GetMapping("/diff")
    @RequireRepoRole(RepoRole.GUEST)
    public Result<DiffResult> branchDiff(@PathVariable Long repoId,
                                         @RequestParam String base, @RequestParam String head,
                                         @RequestParam(defaultValue = "false") boolean direct) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        return Result.ok(diffService.diffBranches(repo, base, head, direct));
    }

    // ---------- 网页提交（上传/新建/编辑/删除，一次请求产生一个真实提交） ----------

    @PostMapping("/commit")
    @RequireRepoRole(RepoRole.DEVELOPER)
    @OpLog(action = "WEB_COMMIT", repoIdParam = "repoId")
    public Result<CommitInfo> webCommit(@PathVariable Long repoId,
                                        @RequestParam String branch,
                                        @RequestParam String message,
                                        @RequestParam(required = false, defaultValue = "") String dir,
                                        @RequestParam(required = false) MultipartFile[] files,
                                        @RequestParam(required = false) List<String> deletes) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        List<GitFileService.FileChange> changes = new ArrayList<>();
        String base = browseService.normalizePath(dir);
        if (files != null) {
            for (MultipartFile f : files) {
                String name = f.getOriginalFilename();
                if (name == null || name.isBlank()) {
                    throw new BizException(400, "上传文件缺少文件名");
                }
                String path = base.isEmpty() ? name : base + "/" + name;
                try {
                    changes.add(new GitFileService.FileChange(path, f.getBytes(), false));
                } catch (IOException e) {
                    throw new BizException(500, "读取上传文件失败: " + name);
                }
            }
        }
        if (deletes != null) {
            for (String p : deletes) {
                changes.add(new GitFileService.FileChange(p, null, true));
            }
        }
        return Result.ok(fileService.commit(repo, branch, message, changes));
    }

    // ---------- 分支 ----------

    @Anonymous
    @GetMapping("/branches")
    @RequireRepoRole(RepoRole.GUEST)
    public Result<List<BranchInfo>> branches(@PathVariable Long repoId) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        return Result.ok(browseService.listBranches(repo));
    }

    @PostMapping("/branches")
    @RequireRepoRole(RepoRole.DEVELOPER)
    @OpLog(action = "CREATE_BRANCH", repoIdParam = "repoId")
    public Result<Void> createBranch(@PathVariable Long repoId, @Valid @RequestBody CreateBranchReq req) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        browseService.createBranch(repo, req.name(), req.fromRef());
        return Result.ok();
    }

    // 分支名可能含斜杠（feature/xxx），编码后 Tomcat 拒绝路径中的 %2F，故用查询参数传递
    @DeleteMapping("/branches")
    @RequireRepoRole(RepoRole.DEVELOPER)
    @OpLog(action = "DELETE_BRANCH", repoIdParam = "repoId")
    public Result<Void> deleteBranch(@PathVariable Long repoId, @RequestParam String name) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        browseService.deleteBranch(repo, name);
        return Result.ok();
    }

    // ---------- 标签 ----------

    @Anonymous
    @GetMapping("/tags")
    @RequireRepoRole(RepoRole.GUEST)
    public Result<List<TagInfo>> tags(@PathVariable Long repoId) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        return Result.ok(browseService.listTags(repo));
    }

    @PostMapping("/tags")
    @RequireRepoRole(RepoRole.DEVELOPER)
    @OpLog(action = "CREATE_TAG", repoIdParam = "repoId")
    public Result<Void> createTag(@PathVariable Long repoId, @Valid @RequestBody CreateTagReq req) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        browseService.createTag(repo, req.name(), req.fromRef());
        return Result.ok();
    }

    @DeleteMapping("/tags")
    @RequireRepoRole(RepoRole.DEVELOPER)
    @OpLog(action = "DELETE_TAG", repoIdParam = "repoId")
    public Result<Void> deleteTag(@PathVariable Long repoId, @RequestParam String name) {
        Repo repo = permissionService.getRepoOrThrow(repoId);
        browseService.deleteTag(repo, name);
        return Result.ok();
    }
}