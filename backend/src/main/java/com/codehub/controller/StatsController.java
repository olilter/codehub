package com.codehub.controller;

import com.codehub.common.Result;
import com.codehub.security.Anonymous;
import com.codehub.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class StatsController {
    private final StatsService statsService;

    @Anonymous
    @GetMapping("/api/repos/{repoId}/stats")
    public Result<Map<String, Object>> repoStats(@PathVariable Long repoId) {
        return Result.ok(statsService.repoStats(repoId));
    }

    @GetMapping("/api/dashboard")
    public Result<Map<String, Object>> dashboard() {
        return Result.ok(statsService.dashboard());
    }
}