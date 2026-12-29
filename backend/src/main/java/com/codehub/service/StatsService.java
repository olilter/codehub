package com.codehub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codehub.entity.*;
import com.codehub.mapper.*;
import com.codehub.security.PermissionService;
import com.codehub.security.RepoRole;
import com.codehub.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevObject;
import org.eclipse.jgit.revwalk.RevSort;
import org.eclipse.jgit.revwalk.RevWalk;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/** 统计看板：仓库活跃度、提交趋势与评审情况 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StatsService {
    private final RepoMapper repoMapper;
    private final RepoMemberMapper memberMapper;
    private final PullRequestMapper prMapper;
    private final IssueMapper issueMapper;
    private final PermissionService permissionService;
    private final GitBrowseService browseService;

    public Map<String, Object> repoStats(Long repoId) {
        Repo repo = permissionService.check(repoId, RepoRole.GUEST);
        Map<String, Object> m = new HashMap<>();

        // 总提交数/贡献者：全仓库所有分支+标签完整遍历（不受30天窗口限制）
        Map<LocalDate, Integer> trend = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        for (int i = 29; i >= 0; i--) {
            trend.put(today.minusDays(i), 0);
        }
        long cutoff = today.minusDays(29).atStartOfDay(ZoneId.systemDefault()).toEpochSecond();
        int totalCommits = 0;
        Set<String> authors = new HashSet<>();
        // Git 打开失败不再吞掉：仓库目录缺失时报错，而不是假装 0 提交
        try (Repository repository = browseService.open(repo)) {
            try (RevWalk rw = new RevWalk(repository)) {
                for (Ref ref : repository.getRefDatabase().getRefsByPrefix(Constants.R_HEADS)) {
                    rw.markStart(rw.parseCommit(ref.getObjectId()));
                }
                for (Ref ref : repository.getRefDatabase().getRefsByPrefix(Constants.R_TAGS)) {
                    ObjectId peeled = ref.getPeeledObjectId() != null ? ref.getPeeledObjectId() : ref.getObjectId();
                    RevObject obj = rw.parseAny(peeled);
                    if (obj instanceof RevCommit c) {
                        rw.markStart(c);
                    }
                }
                rw.sort(RevSort.TOPO);
                rw.sort(RevSort.COMMIT_TIME_DESC);
                for (RevCommit c : rw) {
                    totalCommits++;
                    // 按邮箱去重：显示名可重复/可改，邮箱才是贡献者身份
                    authors.add(c.getAuthorIdent().getEmailAddress().toLowerCase());
                }
            }
            // 近30天提交趋势（默认分支）
            var head = repository.resolve(repo.getDefaultBranch() + "^{commit}");
            if (head != null) {
                try (RevWalk rw = new RevWalk(repository)) {
                    rw.markStart(rw.parseCommit(head));
                    rw.sort(RevSort.COMMIT_TIME_DESC);
                    for (RevCommit c : rw) {
                        long t = c.getCommitTime();
                        if (t < cutoff) break;
                        LocalDate day = Instant.ofEpochSecond(t).atZone(ZoneId.systemDefault()).toLocalDate();
                        trend.merge(day, 1, Integer::sum);
                    }
                }
            }
        } catch (com.codehub.common.BizException e) {
            throw e;
        } catch (Exception e) {
            // 空仓库或引用缺失时趋势全为0
            log.warn("统计读取Git失败 repoId={}", repoId, e);
        }
        m.put("totalCommits", totalCommits);
        m.put("authorCount", authors.size());
        m.put("commitTrend", trend.entrySet().stream()
                .map(e -> Map.of("date", e.getKey().toString(), "count", e.getValue())).toList());
        m.put("branchCount", browseService.listBranches(repo).size());
        m.put("tagCount", browseService.listTags(repo).size());
        m.put("memberCount", memberMapper.selectCount(Wrappers.<RepoMember>lambdaQuery()
                .eq(RepoMember::getRepoId, repoId)));

        // 评审情况
        Map<String, Long> prStatus = new LinkedHashMap<>();
        for (String s : List.of("OPEN", "REVIEWING", "MERGED", "REJECTED", "CLOSED")) {
            prStatus.put(s, prMapper.selectCount(Wrappers.<PullRequest>lambdaQuery()
                    .eq(PullRequest::getRepoId, repoId).eq(PullRequest::getStatus, s)));
        }
        m.put("prStatus", prStatus);
        m.put("openIssues", issueMapper.selectCount(Wrappers.<Issue>lambdaQuery()
                .eq(Issue::getRepoId, repoId).eq(Issue::getStatus, "OPEN")));
        // 操作日志含用户名/IP/请求参数，仅管理员日志接口可见，统计接口（匿名可读）不返回
        return m;
    }

    /** 个人工作台：我的仓库/待办概览（排除已删除仓库，逻辑删除自动过滤） */
    public Map<String, Object> dashboard() {
        Long userId = UserContext.userId();
        List<RepoMember> memberships = memberMapper.selectList(Wrappers.<RepoMember>lambdaQuery()
                .eq(RepoMember::getUserId, userId));
        List<Long> memberRepoIds = memberships.stream().map(RepoMember::getRepoId).toList();
        List<Long> liveRepoIds = memberRepoIds.isEmpty() ? List.of()
                : repoMapper.selectBatchIds(memberRepoIds).stream().map(Repo::getId).toList();
        Map<String, Object> m = new HashMap<>();
        m.put("myRepoCount", liveRepoIds.size());
        m.put("ownedRepoCount", repoMapper.selectCount(Wrappers.<Repo>lambdaQuery().eq(Repo::getOwnerId, userId)));
        if (liveRepoIds.isEmpty()) {
            m.put("openPrCount", 0);
            m.put("myOpenPrCount", 0);
            m.put("assignedIssueCount", 0);
        } else {
            m.put("openPrCount", prMapper.selectCount(Wrappers.<PullRequest>lambdaQuery()
                    .in(PullRequest::getRepoId, liveRepoIds).in(PullRequest::getStatus, "OPEN", "REVIEWING")));
            m.put("myOpenPrCount", prMapper.selectCount(Wrappers.<PullRequest>lambdaQuery()
                    .eq(PullRequest::getAuthorId, userId).in(PullRequest::getStatus, "OPEN", "REVIEWING")));
            m.put("assignedIssueCount", issueMapper.selectCount(Wrappers.<Issue>lambdaQuery()
                    .eq(Issue::getAssigneeId, userId).eq(Issue::getStatus, "OPEN")
                    .in(Issue::getRepoId, liveRepoIds)));
        }
        return m;
    }
}