package com.codehub.mcp;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codehub.common.BizException;
import com.codehub.dto.BrowseDtos.BlobContent;
import com.codehub.entity.PullRequest;
import com.codehub.entity.Repo;
import com.codehub.mapper.PullRequestMapper;
import com.codehub.security.PermissionService;
import com.codehub.security.RepoRole;
import com.codehub.service.GitBrowseService;
import com.codehub.service.GitDiffService;
import com.codehub.service.PrService;
import com.codehub.service.RepoService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * MCP 只读工具集：把平台的代码浏览/提交历史/Diff/PR 查询能力暴露给外部 Agent。
 * 与 Agent 内部工具（ToolRegistry）不同，这里运行在同步请求线程，
 * UserContext 由 AuthInterceptor 设置，直接复用 PermissionService 做仓库级鉴权。
 * 不提供任何写操作——外部 Agent 只能读，评审与合并仍须人在平台内完成。
 */
@Component
@RequiredArgsConstructor
public class McpTools {
    private final RepoService repoService;
    private final GitBrowseService browseService;
    private final GitDiffService diffService;
    private final PrService prService;
    private final PullRequestMapper prMapper;
    private final PermissionService permissionService;
    private final ObjectMapper objectMapper;

    private static final int OUTPUT_BUDGET = 20000;

    public record Tool(String name, String description, Map<String, Object> inputSchema) {}

    private static Map<String, Object> schema(Map<String, Object> properties, List<String> required) {
        return Map.of("type", "object", "properties", properties, "required", required);
    }

    private static Map<String, Object> prop(String type, String description) {
        return Map.of("type", type, "description", description);
    }

    private static final Map<String, Object> REPO_ID =
            prop("integer", "仓库ID，可先用 list_repos 获取");

    public List<Tool> list() {
        return List.of(
                new Tool("list_repos", "列出当前用户可访问的仓库（我参与的 + 公开仓库），返回 id/名称/拥有者/默认分支/我的角色",
                        schema(Map.of("keyword", prop("string", "按仓库名模糊过滤，可选")), List.of())),
                new Tool("browse_tree", "浏览仓库某个版本下的目录结构",
                        schema(Map.of("repoId", REPO_ID,
                                "ref", prop("string", "分支名/标签/提交SHA，默认默认分支"),
                                "path", prop("string", "目录路径，默认根目录")), List.of("repoId"))),
                new Tool("read_file", "读取仓库中某个文件的完整文本内容",
                        schema(Map.of("repoId", REPO_ID,
                                "path", prop("string", "文件路径，如 src/main.js"),
                                "ref", prop("string", "分支名/标签/提交SHA，默认默认分支")), List.of("repoId", "path"))),
                new Tool("list_commits", "查看某个分支/引用最近的提交历史",
                        schema(Map.of("repoId", REPO_ID,
                                "ref", prop("string", "分支名/标签/提交SHA，默认默认分支"),
                                "limit", prop("integer", "条数 1~50，默认 10")), List.of("repoId"))),
                new Tool("list_branches", "列出仓库所有分支及其指向的提交",
                        schema(Map.of("repoId", REPO_ID), List.of("repoId"))),
                new Tool("list_tags", "列出仓库所有标签",
                        schema(Map.of("repoId", REPO_ID), List.of("repoId"))),
                new Tool("get_commit_diff", "查看单个提交引入的代码差异（含行号）",
                        schema(Map.of("repoId", REPO_ID,
                                "sha", prop("string", "提交SHA")), List.of("repoId", "sha"))),
                new Tool("diff_branches", "对比两个分支/引用的代码差异，默认基于 merge-base 三点比较",
                        schema(Map.of("repoId", REPO_ID,
                                "base", prop("string", "基准分支/引用"),
                                "head", prop("string", "对比分支/引用"),
                                "direct", prop("boolean", "true=跳过 merge-base 直接两点比较，默认 false")),
                                List.of("repoId", "base", "head"))),
                new Tool("merge_preview", "预检 source 分支合入 target 分支是否会产生冲突",
                        schema(Map.of("repoId", REPO_ID,
                                "source", prop("string", "源分支"),
                                "target", prop("string", "目标分支")), List.of("repoId", "source", "target"))),
                new Tool("list_prs", "列出仓库的 Pull Request（编号/标题/分支/状态/作者）",
                        schema(Map.of("repoId", REPO_ID,
                                "status", prop("string", "OPEN/REVIEWING/MERGED/REJECTED/CLOSED/ALL，默认 ALL")),
                                List.of("repoId"))),
                new Tool("get_pr", "查看某个 PR 的详情：描述、审核结论、事件时间线与全部评论（含行级评论）",
                        schema(Map.of("repoId", REPO_ID,
                                "number", prop("integer", "仓库内 PR 编号，如 #8 的 8")), List.of("repoId", "number"))),
                new Tool("get_pr_diff", "查看某个 PR 的完整代码差异（已合并的 PR 返回合并提交引入的变更）",
                        schema(Map.of("repoId", REPO_ID,
                                "number", prop("integer", "仓库内 PR 编号")), List.of("repoId", "number")))
        );
    }

    /** 执行工具，返回文本结果；业务异常向上抛由 McpServer 包装为 isError */
    public String execute(String name, JsonNode args) throws Exception {
        return switch (name) {
            case "list_repos" -> json(repoService.listAccessible(args.path("keyword").asText(null)));
            case "browse_tree" -> {
                Repo repo = guestRepo(args);
                yield json(browseService.listTree(repo, ref(repo, args), args.path("path").asText("")));
            }
            case "read_file" -> {
                Repo repo = guestRepo(args);
                String path = args.path("path").asText("");
                if (path.isBlank()) throw new BizException(400, "缺少 path 参数");
                BlobContent blob = browseService.getBlob(repo, ref(repo, args), path);
                yield blob.binary() ? "该文件是二进制文件，无法以文本读取" : truncate(blob.content());
            }
            case "list_commits" -> {
                Repo repo = guestRepo(args);
                int limit = Math.max(1, Math.min(50, args.path("limit").asInt(10)));
                // listCommits 会多取一条供前端判断 hasMore，这里裁掉
                var commits = browseService.listCommits(repo, ref(repo, args), 1, limit);
                yield json(commits.size() > limit ? commits.subList(0, limit) : commits);
            }
            case "list_branches" -> json(browseService.listBranches(guestRepo(args)));
            case "list_tags" -> json(browseService.listTags(guestRepo(args)));
            case "get_commit_diff" -> {
                Repo repo = guestRepo(args);
                String sha = args.path("sha").asText("");
                if (sha.isBlank()) throw new BizException(400, "缺少 sha 参数");
                yield json(diffService.diffCommit(repo, sha));
            }
            case "diff_branches" -> {
                Repo repo = guestRepo(args);
                String base = args.path("base").asText("");
                String head = args.path("head").asText("");
                if (base.isBlank() || head.isBlank()) throw new BizException(400, "缺少 base/head 参数");
                yield json(diffService.diffBranches(repo, base, head, args.path("direct").asBoolean(false)));
            }
            case "merge_preview" -> {
                Repo repo = guestRepo(args);
                String source = args.path("source").asText("");
                String target = args.path("target").asText("");
                if (source.isBlank() || target.isBlank()) throw new BizException(400, "缺少 source/target 参数");
                yield json(diffService.previewMerge(repo, source, target));
            }
            case "list_prs" -> {
                Repo repo = guestRepo(args);
                yield json(prService.list(repo.getId(), args.path("status").asText("ALL")));
            }
            case "get_pr" -> {
                PullRequest pr = resolvePr(args);
                Map<String, Object> detail = prService.detail(pr.getId());
                detail.put("comments", prService.listComments(pr.getId()));
                yield json(detail);
            }
            case "get_pr_diff" -> json(prService.diff(resolvePr(args).getId()));
            default -> throw new BizException(400, "未知工具: " + name);
        };
    }

    public boolean has(String name) {
        return list().stream().anyMatch(t -> t.name().equals(name));
    }

    private Repo guestRepo(JsonNode args) {
        long repoId = args.path("repoId").asLong(0);
        if (repoId <= 0) throw new BizException(400, "缺少 repoId 参数");
        return permissionService.check(repoId, RepoRole.GUEST);
    }

    private String ref(Repo repo, JsonNode args) {
        String r = args.path("ref").asText("");
        return r.isBlank() ? repo.getDefaultBranch() : r;
    }

    /** 对外用仓库内编号（PR #n），内部解析为全局主键；权限由后续 PrService 调用校验 */
    private PullRequest resolvePr(JsonNode args) {
        long repoId = args.path("repoId").asLong(0);
        int number = args.path("number").asInt(0);
        if (repoId <= 0 || number <= 0) throw new BizException(400, "缺少 repoId/number 参数");
        permissionService.check(repoId, RepoRole.GUEST);
        PullRequest pr = prMapper.selectOne(Wrappers.<PullRequest>lambdaQuery()
                .eq(PullRequest::getRepoId, repoId).eq(PullRequest::getNumber, number));
        if (pr == null) throw new BizException(404, "PR #" + number + " 不存在");
        return pr;
    }

    private String json(Object value) throws Exception {
        return truncate(objectMapper.writeValueAsString(value));
    }

    private String truncate(String s) {
        return s.length() > OUTPUT_BUDGET
                ? s.substring(0, OUTPUT_BUDGET) + "\n…(输出过长，已截断)" : s;
    }
}