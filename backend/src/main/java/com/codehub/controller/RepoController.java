package com.codehub.controller;

import com.codehub.aspect.OpLog;
import com.codehub.common.Result;
import com.codehub.dto.Requests.*;
import com.codehub.security.Anonymous;
import com.codehub.service.RepoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/repos")
@RequiredArgsConstructor
public class RepoController {
    private final RepoService repoService;

    @PostMapping
    @OpLog(action = "CREATE_REPO")
    public Result<Map<String, Object>> create(@Valid @RequestBody CreateRepoReq req) {
        return Result.ok(repoService.create(req.name(), req.description(),
                Boolean.TRUE.equals(req.isPublic()), !Boolean.FALSE.equals(req.initReadme())));
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list(@RequestParam(required = false) String keyword) {
        return Result.ok(repoService.listAccessible(keyword));
    }

    @Anonymous
    @GetMapping("/{repoId}")
    public Result<Map<String, Object>> detail(@PathVariable Long repoId) {
        return Result.ok(repoService.detail(repoId));
    }

    @PutMapping("/{repoId}")
    @OpLog(action = "UPDATE_REPO", repoIdParam = "repoId")
    public Result<Void> update(@PathVariable Long repoId, @Valid @RequestBody UpdateRepoReq req) {
        repoService.update(repoId, req.description(), req.visibility(), req.defaultBranch());
        return Result.ok();
    }

    @DeleteMapping("/{repoId}")
    @OpLog(action = "DELETE_REPO", repoIdParam = "repoId")
    public Result<Void> delete(@PathVariable Long repoId) {
        repoService.delete(repoId);
        return Result.ok();
    }

    // ---------- 成员管理 ----------

    @Anonymous
    @GetMapping("/{repoId}/members")
    public Result<List<Map<String, Object>>> members(@PathVariable Long repoId) {
        return Result.ok(repoService.listMembers(repoId));
    }

    @PostMapping("/{repoId}/members")
    @OpLog(action = "ADD_MEMBER", repoIdParam = "repoId")
    public Result<Void> addMember(@PathVariable Long repoId, @Valid @RequestBody AddMemberReq req) {
        repoService.addMember(repoId, req.username(), req.role());
        return Result.ok();
    }

    @PutMapping("/{repoId}/members/{userId}")
    @OpLog(action = "UPDATE_MEMBER", repoIdParam = "repoId")
    public Result<Void> updateMember(@PathVariable Long repoId, @PathVariable Long userId,
                                     @Valid @RequestBody UpdateMemberReq req) {
        repoService.updateMemberRole(repoId, userId, req.role());
        return Result.ok();
    }

    @DeleteMapping("/{repoId}/members/{userId}")
    @OpLog(action = "REMOVE_MEMBER", repoIdParam = "repoId")
    public Result<Void> removeMember(@PathVariable Long repoId, @PathVariable Long userId) {
        repoService.removeMember(repoId, userId);
        return Result.ok();
    }
}