package com.codehub.controller;

import com.codehub.agent.AiReviewService;
import com.codehub.aspect.OpLog;
import com.codehub.common.Result;
import com.codehub.dto.DiffDtos.DiffResult;
import com.codehub.dto.Requests.CreatePrReq;
import com.codehub.dto.Requests.PrCommentReq;
import com.codehub.dto.Requests.ReviewReq;
import com.codehub.entity.PrComment;
import com.codehub.entity.PullRequest;
import com.codehub.security.Anonymous;
import com.codehub.service.GitDiffService;
import com.codehub.service.PrService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class PrController {
    private final PrService prService;
    private final AiReviewService aiReviewService;

    /** AI 初审：SSE 流式返回 Agent 执行过程，结束后意见以 AI 身份落评论区（写操作用 POST）。
     *  审计走 agent_task 表：SSE 立即返回，@OpLog 会在流开始时误记成功，故不加 */
    @PostMapping("/api/prs/{prId}/ai-review")
    public SseEmitter aiReview(@PathVariable Long prId) {
        return aiReviewService.start(prId);
    }

    @PostMapping("/api/repos/{repoId}/prs")
    @OpLog(action = "CREATE_PR", repoIdParam = "repoId")
    public Result<PullRequest> create(@PathVariable Long repoId, @Valid @RequestBody CreatePrReq req) {
        return Result.ok(prService.create(repoId, req.title(), req.description(),
                req.sourceBranch(), req.targetBranch()));
    }

    @Anonymous
    @GetMapping("/api/repos/{repoId}/prs")
    public Result<List<Map<String, Object>>> list(@PathVariable Long repoId,
                                                  @RequestParam(required = false) String status) {
        return Result.ok(prService.list(repoId, status));
    }

    @Anonymous
    @GetMapping("/api/prs/{prId}")
    public Result<Map<String, Object>> detail(@PathVariable Long prId) {
        return Result.ok(prService.detail(prId));
    }

    @Anonymous
    @GetMapping("/api/prs/{prId}/diff")
    public Result<DiffResult> diff(@PathVariable Long prId) {
        return Result.ok(prService.diff(prId));
    }

    @Anonymous
    @GetMapping("/api/prs/{prId}/merge-preview")
    public Result<GitDiffService.MergePreview> mergePreview(@PathVariable Long prId) {
        return Result.ok(prService.mergePreview(prId));
    }

    @Anonymous
    @GetMapping("/api/prs/{prId}/comments")
    public Result<List<Map<String, Object>>> comments(@PathVariable Long prId) {
        return Result.ok(prService.listComments(prId));
    }

    @PostMapping("/api/prs/{prId}/comments")
    @OpLog(action = "PR_COMMENT")
    public Result<PrComment> comment(@PathVariable Long prId, @Valid @RequestBody PrCommentReq req) {
        return Result.ok(prService.comment(prId, req.content(), req.filePath(), req.lineNumber(), req.commitSha(), req.side()));
    }

    @DeleteMapping("/api/prs/{prId}/comments/{commentId}")
    @OpLog(action = "DELETE_PR_COMMENT")
    public Result<Void> deleteComment(@PathVariable Long prId, @PathVariable Long commentId) {
        prService.deleteComment(prId, commentId);
        return Result.ok();
    }

    @PostMapping("/api/prs/{prId}/review")
    @OpLog(action = "PR_REVIEW")
    public Result<Void> review(@PathVariable Long prId, @Valid @RequestBody ReviewReq req) {
        prService.review(prId, req.verdict(), req.comment());
        return Result.ok();
    }

    @PostMapping("/api/prs/{prId}/merge")
    @OpLog(action = "MERGE_PR")
    public Result<String> merge(@PathVariable Long prId) {
        return Result.ok(prService.merge(prId));
    }

    @PostMapping("/api/prs/{prId}/close")
    @OpLog(action = "CLOSE_PR")
    public Result<Void> close(@PathVariable Long prId) {
        prService.close(prId);
        return Result.ok();
    }

    @PostMapping("/api/prs/{prId}/reopen")
    @OpLog(action = "REOPEN_PR")
    public Result<Void> reopen(@PathVariable Long prId) {
        prService.reopen(prId);
        return Result.ok();
    }
}