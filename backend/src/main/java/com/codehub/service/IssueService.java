package com.codehub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codehub.common.BizException;
import com.codehub.entity.*;
import com.codehub.mapper.*;
import com.codehub.security.PermissionService;
import com.codehub.security.RepoRole;
import com.codehub.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class IssueService {
    private final IssueMapper issueMapper;
    private final IssueCommentMapper commentMapper;
    private final RepoMemberMapper memberMapper;
    private final PermissionService permissionService;
    private final NotificationService notificationService;
    private final AuthService authService;

    @Transactional
    public Issue create(Long repoId, String title, String content, Long assigneeId) {
        permissionService.check(repoId, RepoRole.DEVELOPER);
        if (title == null || title.isBlank()) {
            throw new BizException(400, "标题不能为空");
        }
        if (assigneeId != null) {
            checkMember(repoId, assigneeId);
        }
        Issue issue = new Issue();
        issue.setRepoId(repoId);
        issue.setNumber(nextNumber(repoId));
        issue.setTitle(title.trim());
        issue.setContent(content);
        issue.setStatus("OPEN");
        issue.setAuthorId(UserContext.userId());
        issue.setAssigneeId(assigneeId);
        issueMapper.insert(issue);
        if (assigneeId != null) {
            notificationService.notifyUsers(List.of(assigneeId), UserContext.userId(), "ISSUE_ASSIGNED",
                "你被指派了任务 #" + issue.getNumber(), title, "/repo/" + repoId + "/issue/" + issue.getId());
        }
        return issue;
    }

    public List<Map<String, Object>> list(Long repoId, String status) {
        permissionService.check(repoId, RepoRole.GUEST);
        var q = Wrappers.<Issue>lambdaQuery().eq(Issue::getRepoId, repoId).orderByDesc(Issue::getId);
        if (status != null && !status.isBlank() && !"ALL".equals(status)) {
            q.eq(Issue::getStatus, status);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Issue i : issueMapper.selectList(q)) {
            result.add(briefMap(i));
        }
        return result;
    }

    public Map<String, Object> detail(Long issueId) {
        Issue issue = getOrThrow(issueId);
        permissionService.check(issue.getRepoId(), RepoRole.GUEST);
        Map<String, Object> m = briefMap(issue);
        m.put("content", issue.getContent());
        m.put("closedAt", issue.getClosedAt());
        List<Map<String, Object>> comments = new ArrayList<>();
        for (IssueComment c : commentMapper.selectList(Wrappers.<IssueComment>lambdaQuery()
                .eq(IssueComment::getIssueId, issueId).orderByAsc(IssueComment::getId))) {
            Map<String, Object> cm = new HashMap<>();
            cm.put("id", c.getId());
            cm.put("content", c.getContent());
            cm.put("createdAt", c.getCreatedAt());
            cm.put("user", authService.userInfo(authService.getById(c.getUserId())));
            comments.add(cm);
        }
        m.put("comments", comments);
        return m;
    }

    @Transactional
    public void comment(Long issueId, String content) {
        Issue issue = getOrThrow(issueId);
        permissionService.check(issue.getRepoId(), RepoRole.DEVELOPER);
        if (content == null || content.isBlank()) {
            throw new BizException(400, "评论内容不能为空");
        }
        IssueComment c = new IssueComment();
        c.setIssueId(issueId);
        c.setUserId(UserContext.userId());
        c.setContent(content.trim());
        commentMapper.insert(c);
        Set<Long> targets = new HashSet<>();
        targets.add(issue.getAuthorId());
        if (issue.getAssigneeId() != null) targets.add(issue.getAssigneeId());
        notificationService.notifyUsers(targets, UserContext.userId(), "ISSUE_COMMENTED",
                "任务 #" + issue.getNumber() + " 有新评论", content,
                "/repo/" + issue.getRepoId() + "/issue/" + issueId);
    }

    @Transactional
    public void assign(Long issueId, Long assigneeId) {
        Issue issue = getOrThrow(issueId);
        permissionService.check(issue.getRepoId(), RepoRole.DEVELOPER);
        if (assigneeId != null) {
            checkMember(issue.getRepoId(), assigneeId);
        }
        issue.setAssigneeId(assigneeId);
        issueMapper.updateById(issue);
        if (assigneeId != null) {
            notificationService.notifyUsers(List.of(assigneeId), UserContext.userId(), "ISSUE_ASSIGNED",
                    "你被指派了任务 #" + issue.getNumber(), issue.getTitle(),
                    "/repo/" + issue.getRepoId() + "/issue/" + issueId);
        }
    }

    @Transactional
    public void changeStatus(Long issueId, String status) {
        Issue issue = getOrThrow(issueId);
        permissionService.check(issue.getRepoId(), RepoRole.DEVELOPER);
        if (!"OPEN".equals(status) && !"CLOSED".equals(status)) {
            throw new BizException(400, "状态必须为 OPEN 或 CLOSED");
        }
        issue.setStatus(status);
        issue.setClosedAt("CLOSED".equals(status) ? LocalDateTime.now() : null);
        issueMapper.updateById(issue);
    }

    private Issue getOrThrow(Long issueId) {
        Issue issue = issueMapper.selectById(issueId);
        if (issue == null) {
            throw new BizException(404, "任务不存在");
        }
        return issue;
    }

    private void checkMember(Long repoId, Long userId) {
        if (memberMapper.selectCount(Wrappers.<RepoMember>lambdaQuery()
                .eq(RepoMember::getRepoId, repoId).eq(RepoMember::getUserId, userId)) == 0) {
            throw new BizException(400, "指派人必须是仓库成员");
        }
    }

    private int nextNumber(Long repoId) {
        Issue last = issueMapper.selectOne(Wrappers.<Issue>lambdaQuery()
                .eq(Issue::getRepoId, repoId).orderByDesc(Issue::getNumber).last("LIMIT 1"));
        return last == null ? 1 : last.getNumber() + 1;
    }

    private Map<String, Object> briefMap(Issue i) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", i.getId());
        m.put("repoId", i.getRepoId());
        m.put("number", i.getNumber());
        m.put("title", i.getTitle());
        m.put("status", i.getStatus());
        m.put("createdAt", i.getCreatedAt());
        m.put("author", authService.userInfo(authService.getById(i.getAuthorId())));
        User assignee = i.getAssigneeId() == null ? null : authService.getById(i.getAssigneeId());
        m.put("assignee", assignee == null ? null : authService.userInfo(assignee));
        m.put("commentCount", commentMapper.selectCount(Wrappers.<IssueComment>lambdaQuery()
                .eq(IssueComment::getIssueId, i.getId())));
        return m;
    }
}