package com.codehub.controller;

import com.codehub.aspect.OpLog;
import com.codehub.common.Result;
import com.codehub.dto.Requests.AssignReq;
import com.codehub.dto.Requests.ContentReq;
import com.codehub.dto.Requests.CreateIssueReq;
import com.codehub.dto.Requests.StatusReq;
import com.codehub.entity.Issue;
import com.codehub.security.Anonymous;
import com.codehub.service.IssueService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class IssueController {
    private final IssueService issueService;

    @PostMapping("/api/repos/{repoId}/issues")
    @OpLog(action = "CREATE_ISSUE", repoIdParam = "repoId")
    public Result<Issue> create(@PathVariable Long repoId, @Valid @RequestBody CreateIssueReq req) {
        return Result.ok(issueService.create(repoId, req.title(), req.content(), req.assigneeId()));
    }

    @Anonymous
    @GetMapping("/api/repos/{repoId}/issues")
    public Result<List<Map<String, Object>>> list(@PathVariable Long repoId,
                                                  @RequestParam(required = false) String status) {
        return Result.ok(issueService.list(repoId, status));
    }

    @Anonymous
    @GetMapping("/api/issues/{issueId}")
    public Result<Map<String, Object>> detail(@PathVariable Long issueId) {
        return Result.ok(issueService.detail(issueId));
    }

    @PostMapping("/api/issues/{issueId}/comments")
    @OpLog(action = "ISSUE_COMMENT")
    public Result<Void> comment(@PathVariable Long issueId, @Valid @RequestBody ContentReq req) {
        issueService.comment(issueId, req.content());
        return Result.ok();
    }

    @DeleteMapping("/api/issues/{issueId}/comments/{commentId}")
    @OpLog(action = "DELETE_ISSUE_COMMENT")
    public Result<Void> deleteComment(@PathVariable Long issueId, @PathVariable Long commentId) {
        issueService.deleteComment(issueId, commentId);
        return Result.ok();
    }

    @PutMapping("/api/issues/{issueId}/assignee")
    @OpLog(action = "ASSIGN_ISSUE")
    public Result<Void> assign(@PathVariable Long issueId, @RequestBody AssignReq req) {
        issueService.assign(issueId, req.assigneeId());
        return Result.ok();
    }

    @PutMapping("/api/issues/{issueId}/status")
    @OpLog(action = "ISSUE_STATUS")
    public Result<Void> changeStatus(@PathVariable Long issueId, @Valid @RequestBody StatusReq req) {
        issueService.changeStatus(issueId, req.status());
        return Result.ok();
    }
}