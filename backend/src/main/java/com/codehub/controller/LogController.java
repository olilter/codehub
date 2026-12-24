package com.codehub.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codehub.common.Result;
import com.codehub.entity.OperationLog;
import com.codehub.mapper.OperationLogMapper;
import com.codehub.security.PermissionService;
import com.codehub.security.RepoRole;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class LogController {
    private final OperationLogMapper logMapper;
    private final PermissionService permissionService;

    @GetMapping("/api/repos/{repoId}/logs")
    public Result<List<OperationLog>> repoLogs(@PathVariable Long repoId,
                                               @RequestParam(defaultValue = "100") int limit) {
        permissionService.check(repoId, RepoRole.ADMIN);
        return Result.ok(logMapper.selectList(Wrappers.<OperationLog>lambdaQuery()
                .eq(OperationLog::getRepoId, repoId)
                .orderByDesc(OperationLog::getId)
                .last("LIMIT " + Math.min(Math.max(limit, 1), 500))));
    }
}