package com.codehub.agent;

import com.codehub.agent.LlmClient.ToolSpec;
import com.codehub.dto.BrowseDtos.BlobContent;
import com.codehub.dto.BrowseDtos.CommitInfo;
import com.codehub.dto.DiffDtos.DiffResult;
import com.codehub.dto.DiffDtos.FileDiff;
import com.codehub.dto.DiffDtos.DiffHunk;
import com.codehub.dto.DiffDtos.DiffLine;
import com.codehub.entity.PullRequest;
import com.codehub.entity.Repo;
import com.codehub.service.GitBrowseService;
import com.codehub.service.GitDiffService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Agent 只读工具集：全部绑定在当前 PR 所属仓库内（repo 作用域），
 * 不提供任何写操作；输出统一截断，防止撑爆模型上下文。
 * 注意：这里直接调 Git 服务而非 PrService——异步线程没有 UserContext，
 * 权限已在 SSE 请求线程完成校验。
 */
@Component
@RequiredArgsConstructor
public class ToolRegistry {
    private final GitBrowseService browseService;
    private final GitDiffService diffService;
    private final ObjectMapper objectMapper;

    private static final int DIFF_BUDGET = 14000;
    private static final int FILE_BUDGET = 8000;

    public record ToolContext(Repo repo, PullRequest pr) {}

    public List<ToolSpec> specs() {
        return List.of(
                new ToolSpec("get_pr_diff", "获取当前PR的完整代码差异（含行号），评审的第一步",
                        Map.of("type", "object", "properties", Map.of())),
                new ToolSpec("read_file", "读取仓库中某个文件的完整内容，用于理解diff上下文",
                        Map.of("type", "object",
                                "properties", Map.of(
                                        "path", Map.of("type", "string", "description", "文件路径，如 src/main.js"),
                                        "ref", Map.of("type", "string", "description", "分支名或提交SHA，默认PR源分支")),
                                "required", List.of("path"))),
                new ToolSpec("list_commits", "查看某分支最近的提交历史",
                        Map.of("type", "object",
                                "properties", Map.of(
                                        "branch", Map.of("type", "string", "description", "分支名，默认PR源分支"),
                                        "limit", Map.of("type", "integer", "description", "条数，1~20，默认10")))),
                new ToolSpec("merge_preview", "预检当前PR能否干净合并（是否存在冲突）",
                        Map.of("type", "object", "properties", Map.of())));
    }

    public String execute(ToolContext ctx, String name, String argumentsJson) {
        try {
            JsonNode args = argumentsJson == null || argumentsJson.isBlank()
                    ? objectMapper.createObjectNode() : objectMapper.readTree(argumentsJson);
            String result = switch (name) {
                case "get_pr_diff" -> renderDiff(diff(ctx));
                case "read_file" -> readFile(ctx, args.path("path").asText(""),
                        args.path("ref").asText(ctx.pr().getSourceBranch()));
                case "list_commits" -> listCommits(ctx, args.path("branch").asText(ctx.pr().getSourceBranch()),
                        Math.max(1, Math.min(20, args.path("limit").asInt(10))));
                case "merge_preview" -> mergePreview(ctx);
                default -> "未知工具: " + name;
            };
            return result;
        } catch (Exception e) {
            // 工具失败作为观察结果反馈给模型，让它自行调整，而不是中断整个循环
            return "工具执行失败: " + e.getMessage();
        }
    }

    private DiffResult diff(ToolContext ctx) {
        PullRequest pr = ctx.pr();
        if ("MERGED".equals(pr.getStatus()) && pr.getMergeSha() != null) {
            return diffService.diffCommit(ctx.repo(), pr.getMergeSha());
        }
        try {
            return diffService.diffBranches(ctx.repo(), pr.getTargetBranch(), pr.getSourceBranch());
        } catch (com.codehub.common.BizException e) {
            // 与网页端对齐：源分支被删时退回发起时快照
            if (e.getCode() == 404 && pr.getSourceSha() != null) {
                return diffService.diffBranches(ctx.repo(), pr.getTargetBranch(), pr.getSourceSha());
            }
            throw e;
        }
    }

    private String renderDiff(DiffResult diff) {
        StringBuilder sb = new StringBuilder();
        sb.append("差异概览: ").append(diff.fileCount()).append(" 个文件, +")
                .append(diff.additions()).append(" / -").append(diff.deletions()).append("\n");
        for (FileDiff f : diff.files()) {
            sb.append("\n### ").append(f.newPath()).append(" (").append(f.changeType())
                    .append(", +").append(f.additions()).append("/-").append(f.deletions()).append(")\n");
            for (DiffHunk h : f.hunks()) {
                sb.append("@@ -").append(h.oldStart()).append(",").append(h.oldCount())
                        .append(" +").append(h.newStart()).append(",").append(h.newCount()).append(" @@\n");
                for (DiffLine l : h.lines()) {
                    switch (l.type()) {
                        case "ADD" -> sb.append("+ L").append(l.newLine()).append(": ").append(l.text()).append('\n');
                        case "DELETE" -> sb.append("- L").append(l.oldLine()).append(": ").append(l.text()).append('\n');
                        default -> sb.append("  L").append(l.newLine()).append(": ").append(l.text()).append('\n');
                    }
                    if (sb.length() > DIFF_BUDGET) {
                        return sb.append("\n…(diff 过长，已截断；可用 read_file 查看具体文件)").toString();
                    }
                }
            }
        }
        return sb.toString();
    }

    private String readFile(ToolContext ctx, String path, String ref) {
        if (path.isBlank()) return "缺少 path 参数";
        BlobContent blob = browseService.getBlob(ctx.repo(), ref, path);
        if (blob.binary()) return "该文件是二进制文件，无法以文本读取";
        String content = blob.content();
        if (content.length() > FILE_BUDGET) {
            return content.substring(0, FILE_BUDGET) + "\n…(文件过长，已截断)";
        }
        return content;
    }

    private String listCommits(ToolContext ctx, String branch, int limit) {
        List<CommitInfo> commits = browseService.listCommits(ctx.repo(), branch, 1, limit);
        if (commits.isEmpty()) return "该分支没有提交";
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());
        StringBuilder sb = new StringBuilder("分支 " + branch + " 最近提交:\n");
        for (CommitInfo c : commits) {
            sb.append(c.shortSha()).append("  ").append(c.shortMessage())
                    .append("  (").append(c.authorName()).append(", ")
                    .append(fmt.format(Instant.ofEpochMilli(c.time()))).append(")\n");
        }
        return sb.toString();
    }

    private String mergePreview(ToolContext ctx) {
        GitDiffService.MergePreview p = diffService.previewMerge(ctx.repo(),
                ctx.pr().getSourceBranch(), ctx.pr().getTargetBranch());
        if (p.alreadyUpToDate()) return "目标分支已包含源分支全部提交，无需合并";
        if (p.clean()) return "可以干净合并，无冲突";
        return "存在合并冲突，冲突文件: " + String.join(", ", p.conflicts());
    }
}