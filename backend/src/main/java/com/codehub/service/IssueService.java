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
    private final RepoMapper repoMapper;
    private final PermissionService permissionService;
    private final NotificationService notificationService;
    private final AuthService authService;

    // READ_COMMITTED：取号须读到最新已提交值，RR 快照读会让行锁串行化失效
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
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
        issue.setTitle(title.trim());
        issue.setContent(content);
        issue.setStatus("OPEN");
        issue.setAuthorId(UserContext.userId());
        issue.setAssigneeId(assigneeId);
        // 锁仓库行串行取号，并发创建不会撞唯一键
        repoMapper.lockForNumber(repoId);
        // 并发创建时 max+1 可能撞唯一键，重试重新取号
        for (int attempt = 0; ; attempt++) {
            issue.setNumber(nextNumber(repoId));
            try {
                issueMapper.insert(issue);
                break;
            } catch (org.springframework.dao.DuplicateKeyException e) {
                if (attempt >= 2) {
                    throw new BizException(409, "任务编号分配冲突，请重试");
                }
            }
        }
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
        Issue issue = getVisibleIssue(issueId);
        Repo repo = permissionService.getRepoOrThrow(issue.getRepoId());
        RepoRole myRole = permissionService.resolveRole(UserContext.userId(), repo);
        boolean canAdmin = myRole != null && myRole.covers(RepoRole.ADMIN);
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
            cm.put("user", authService.userInfoById(c.getUserId()));
            cm.put("canDelete", canAdmin || (UserContext.userId() != null && UserContext.userId().equals(c.getUserId())));
            comments.add(cm);
        }
        m.put("comments", comments);
        return m;
    }

    @Transactional
    public void deleteComment(Long issueId, Long commentId) {
        Issue issue = getVisibleIssue(issueId);
        IssueComment c = commentMapper.selectById(commentId);
        if (c == null || !c.getIssueId().equals(issueId)) {
            throw new BizException(404, "评论不存在");
        }
        Repo repo = permissionService.getRepoOrThrow(issue.getRepoId());
        RepoRole role = permissionService.resolveRole(UserContext.userId(), repo);
        if (!c.getUserId().equals(UserContext.userId()) && (role == null || !role.covers(RepoRole.ADMIN))) {
            throw new BizException(403, "只能删除自己的评论");
        }
        commentMapper.deleteById(commentId);
    }

    @Transactional
    public void comment(Long issueId, String content) {
        Issue issue = getVisibleIssue(issueId);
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
        Issue issue = getVisibleIssue(issueId);
        permissionService.check(issue.getRepoId(), RepoRole.DEVELOPER);
        if (assigneeId != null) {
            checkMember(issue.getRepoId(), assigneeId);
        }
        // updateById 默认忽略 null 字段，取消指派必须显式 set null
        issueMapper.update(null, Wrappers.<Issue>lambdaUpdate()
                .eq(Issue::getId, issueId)
                .set(Issue::getAssigneeId, assigneeId));
        if (assigneeId != null) {
            notificationService.notifyUsers(List.of(assigneeId), UserContext.userId(), "ISSUE_ASSIGNED",
                    "你被指派了任务 #" + issue.getNumber(), issue.getTitle(),
                    "/repo/" + issue.getRepoId() + "/issue/" + issueId);
        }
    }

    @Transactional
    public void changeStatus(Long issueId, String status) {
        Issue issue = getVisibleIssue(issueId);
        permissionService.check(issue.getRepoId(), RepoRole.DEVELOPER);
        if (!"OPEN".equals(status) && !"CLOSED".equals(status)) {
            throw new BizException(400, "状态必须为 OPEN 或 CLOSED");
        }
        // 重开时 closedAt 需写回 null，updateById 会忽略 null 字段
        issueMapper.update(null, Wrappers.<Issue>lambdaUpdate()
                .eq(Issue::getId, issueId)
                .set(Issue::getStatus, status)
                .set(Issue::getClosedAt, "CLOSED".equals(status) ? LocalDateTime.now() : null));
    }

    private Issue getOrThrow(Long issueId) {
        Issue issue = issueMapper.selectById(issueId);
        if (issue == null) {
            throw new BizException(404, "任务不存在");
        }
        return issue;
    }

    /** 无权限与不存在统一返回"任务不存在"，防止私有仓库探测编号存在性 */
    private Issue getVisibleIssue(Long issueId) {
        Issue issue = issueMapper.selectById(issueId);
        if (issue == null) {
            throw new BizException(404, "任务不存在");
        }
        try {
            permissionService.check(issue.getRepoId(), RepoRole.GUEST);
        } catch (BizException e) {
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
        m.put("author", authService.userInfoById(i.getAuthorId()));
        User assignee = i.getAssigneeId() == null ? null : authService.getById(i.getAssigneeId());
        m.put("assignee", assignee == null ? null : authService.userInfo(assignee));
        m.put("commentCount", commentMapper.selectCount(Wrappers.<IssueComment>lambdaQuery()
                .eq(IssueComment::getIssueId, i.getId())));
        return m;
    }
}