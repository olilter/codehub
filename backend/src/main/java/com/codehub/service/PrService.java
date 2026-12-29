package com.codehub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codehub.common.BizException;
import com.codehub.dto.DiffDtos.DiffResult;
import com.codehub.entity.*;
import com.codehub.mapper.*;
import com.codehub.security.PermissionService;
import com.codehub.security.RepoRole;
import com.codehub.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.lib.PersonIdent;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Pull Request 评审流程与状态机：
 * OPEN --(收到他人评论/审核)--> REVIEWING --(审核通过+执行合并)--> MERGED
 *                                     \--(审核拒绝)--> REJECTED
 * OPEN/REVIEWING --(作者或管理员关闭)--> CLOSED --(重开)--> OPEN
 * 全过程评论、审核意见与状态变更写入 pr_event 留痕。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrService {
    private final PullRequestMapper prMapper;
    private final PrCommentMapper commentMapper;
    private final PrReviewMapper reviewMapper;
    private final PrEventMapper eventMapper;
    private final RepoMemberMapper memberMapper;
    private final RepoMapper repoMapper;
    private final PermissionService permissionService;
    private final GitBrowseService browseService;
    private final GitDiffService diffService;
    private final NotificationService notificationService;
    private final AuthService authService;

    // READ_COMMITTED：取号须读到最新已提交值，RR 快照读会让行锁串行化失效
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public PullRequest create(Long repoId, String title, String description,
                              String sourceBranch, String targetBranch) {
        Repo repo = permissionService.check(repoId, RepoRole.DEVELOPER);
        if (title == null || title.isBlank()) {
            throw new BizException(400, "标题不能为空");
        }
        if (sourceBranch.equals(targetBranch)) {
            throw new BizException(400, "源分支与目标分支不能相同");
        }
        var repoGit = browseService.open(repo);
        String sourceSha;
        try {
            sourceSha = browseService.resolveCommit(repoGit, sourceBranch).name();
            browseService.resolveCommit(repoGit, targetBranch);
        } finally {
            repoGit.close();
        }
        PullRequest pr = new PullRequest();
        pr.setRepoId(repoId);
        pr.setTitle(title.trim());
        pr.setDescription(description);
        pr.setSourceBranch(sourceBranch);
        pr.setTargetBranch(targetBranch);
        pr.setSourceSha(sourceSha);
        pr.setStatus("OPEN");
        pr.setAuthorId(UserContext.userId());
        // 锁仓库行串行取号，并发创建不会撞唯一键
        repoMapper.lockForNumber(repoId);
        // 同分支对查重放在加锁之后，并发创建无法做出两个进行中的同向 PR
        assertNoOpenPrBetween(repoId, sourceBranch, targetBranch, null);
        // 并发创建时 max+1 可能撞唯一键，重试重新取号
        for (int attempt = 0; ; attempt++) {
            pr.setNumber(nextNumber(repoId));
            try {
                prMapper.insert(pr);
                break;
            } catch (DuplicateKeyException e) {
                if (attempt >= 2) {
                    throw new BizException(409, "PR编号分配冲突，请重试");
                }
            }
        }
        addEvent(pr.getId(), "CREATED", sourceBranch + " → " + targetBranch);

        notificationService.notifyUsers(adminIds(repoId), UserContext.userId(), "PR_CREATED",
                "新的合并请求 #" + pr.getNumber(), title,
                "/repo/" + repoId + "/pr/" + pr.getId());
        return pr;
    }

    public List<Map<String, Object>> list(Long repoId, String status) {
        permissionService.check(repoId, RepoRole.GUEST);
        var q = Wrappers.<PullRequest>lambdaQuery().eq(PullRequest::getRepoId, repoId)
                .orderByDesc(PullRequest::getId);
        if (status != null && !status.isBlank() && !"ALL".equals(status)) {
            q.eq(PullRequest::getStatus, status);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (PullRequest pr : prMapper.selectList(q)) {
            result.add(briefMap(pr));
        }
        return result;
    }

    public Map<String, Object> detail(Long prId) {
        PullRequest pr = getVisiblePr(prId);
        Map<String, Object> m = briefMap(pr);
        m.put("description", pr.getDescription());
        m.put("sourceSha", pr.getSourceSha());
        m.put("mergeSha", pr.getMergeSha());
        m.put("mergedAt", pr.getMergedAt());
        m.put("reviews", listReviews(prId));
        m.put("events", listEvents(prId));
        return m;
    }

    public DiffResult diff(Long prId) {
        PullRequest pr = getVisiblePr(prId);
        Repo repo = permissionService.getRepoOrThrow(pr.getRepoId());
        // 已合并的PR展示合并提交引入的变更（分支合入后直接对比会为空）
        if ("MERGED".equals(pr.getStatus()) && pr.getMergeSha() != null) {
            return diffService.diffCommit(repo, pr.getMergeSha());
        }
        try {
            return diffService.diffBranches(repo, pr.getTargetBranch(), pr.getSourceBranch());
        } catch (BizException e) {
            // 源分支被删时退回发起时快照，保证历史PR仍可评审
            if (e.getCode() == 404 && pr.getSourceSha() != null) {
                return diffService.diffBranches(repo, pr.getTargetBranch(), pr.getSourceSha());
            }
            throw e;
        }
    }

    public GitDiffService.MergePreview mergePreview(Long prId) {
        PullRequest pr = getVisiblePr(prId);
        Repo repo = permissionService.getRepoOrThrow(pr.getRepoId());
        return diffService.previewMerge(repo, pr.getSourceBranch(), pr.getTargetBranch());
    }

    // ---------- 评论（总体 + 行级） ----------

    @Transactional
    public PrComment comment(Long prId, String content, String filePath, Integer lineNumber, String commitSha, String side) {
        PullRequest pr = getPrOrThrow(prId);
        permissionService.check(pr.getRepoId(), RepoRole.DEVELOPER);
        assertActive(pr);
        if (content == null || content.isBlank()) {
            throw new BizException(400, "评论内容不能为空");
        }
        if ((filePath == null) != (lineNumber == null)) {
            throw new BizException(400, "行级评论需同时提供文件路径与行号");
        }
        if (filePath != null) {
            if (filePath.isBlank()) {
                throw new BizException(400, "行级评论的文件路径不能为空");
            }
            if (lineNumber < 1) {
                throw new BizException(400, "行号必须为正整数");
            }
        }
        if (commitSha != null && !commitSha.matches("(?i)[0-9a-f]{4,40}")) {
            throw new BizException(400, "commitSha 格式非法");
        }
        PrComment c = new PrComment();
        c.setPrId(prId);
        c.setUserId(UserContext.userId());
        c.setContent(content.trim());
        c.setFilePath(filePath);
        c.setLineNumber(lineNumber);
        c.setSide(filePath == null ? null : ("OLD".equals(side) ? "OLD" : "NEW"));
        c.setCommitSha(commitSha != null ? commitSha : pr.getSourceSha());
        commentMapper.insert(c);
        addEvent(prId, "COMMENTED", filePath != null ? filePath + ":" + lineNumber : "总体评论");

        // 他人首次参与 → OPEN 进入 REVIEWING
        if ("OPEN".equals(pr.getStatus()) && !UserContext.userId().equals(pr.getAuthorId())) {
            pr.setStatus("REVIEWING");
            prMapper.updateById(pr);
        }
        notificationService.notifyUsers(participantIds(pr), UserContext.userId(), "PR_COMMENTED",
                "PR #" + pr.getNumber() + " 有新评论", content,
                "/repo/" + pr.getRepoId() + "/pr/" + prId);
        return c;
    }

    /**
     * AI 初审评论：由异步线程调用（无 UserContext），权限已在 SSE 请求线程校验。
     * 与人工评论的关键区别：不触发 OPEN→REVIEWING 状态流转，最终审核权在人。
     */
    @Transactional
    public PrComment aiComment(Long prId, Long aiUserId, String content) {
        PullRequest pr = getPrOrThrow(prId);
        assertActive(pr);
        PrComment c = new PrComment();
        c.setPrId(prId);
        c.setUserId(aiUserId);
        c.setContent(content.trim());
        c.setCommitSha(pr.getSourceSha());
        commentMapper.insert(c);
        PrEvent e = new PrEvent();
        e.setPrId(prId);
        e.setUserId(aiUserId);
        e.setType("AI_COMMENTED");
        e.setDetail("AI 初审意见");
        eventMapper.insert(e);
        notificationService.notifyUsers(participantIds(pr), aiUserId, "PR_AI_REVIEWED",
                "PR #" + pr.getNumber() + " AI 初审完成", "AI 助教发表了初审意见，请在 PR 讨论区查看",
                "/repo/" + pr.getRepoId() + "/pr/" + prId);
        return c;
    }

    public List<Map<String, Object>> listComments(Long prId) {
        PullRequest pr = getVisiblePr(prId);
        List<Map<String, Object>> result = new ArrayList<>();
        for (PrComment c : commentMapper.selectList(Wrappers.<PrComment>lambdaQuery()
                .eq(PrComment::getPrId, prId).orderByAsc(PrComment::getId))) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", c.getId());
            m.put("content", c.getContent());
            m.put("filePath", c.getFilePath());
            m.put("lineNumber", c.getLineNumber());
            m.put("side", c.getSide());
            m.put("commitSha", c.getCommitSha());
            m.put("createdAt", c.getCreatedAt());
            m.put("user", authService.userInfoById(c.getUserId()));
            result.add(m);
        }
        return result;
    }

    @Transactional
    public void deleteComment(Long prId, Long commentId) {
        PullRequest pr = getVisiblePr(prId);
        PrComment c = commentMapper.selectById(commentId);
        if (c == null || !c.getPrId().equals(prId)) {
            throw new BizException(404, "评论不存在");
        }
        RepoRole role = permissionService.resolveRole(UserContext.userId(),
                permissionService.getRepoOrThrow(pr.getRepoId()));
        if (!c.getUserId().equals(UserContext.userId()) && (role == null || !role.covers(RepoRole.ADMIN))) {
            throw new BizException(403, "只能删除自己的评论");
        }
        commentMapper.deleteById(commentId);
    }

    // ---------- 审核 ----------

    @Transactional
    public void review(Long prId, String verdict, String comment) {
        PullRequest pr = getPrOrThrow(prId);
        Repo repo = permissionService.check(pr.getRepoId(), RepoRole.DEVELOPER);
        assertActive(pr);
        if (!"APPROVED".equals(verdict) && !"REJECTED".equals(verdict)) {
            throw new BizException(400, "审核结论必须为 APPROVED 或 REJECTED");
        }
        if (UserContext.userId().equals(pr.getAuthorId())) {
            throw new BizException(400, "不能审核自己发起的PR");
        }
        PrReview review = new PrReview();
        review.setPrId(prId);
        review.setReviewerId(UserContext.userId());
        review.setVerdict(verdict);
        review.setComment(comment);
        reviewMapper.insert(review);

        if ("APPROVED".equals(verdict)) {
            pr.setStatus("REVIEWING");
            addEvent(prId, "REVIEW_APPROVED", comment);
        } else {
            pr.setStatus("REJECTED");
            addEvent(prId, "REVIEW_REJECTED", comment);
        }
        prMapper.updateById(pr);
        notificationService.notifyUsers(participantIds(pr), UserContext.userId(), "PR_REVIEWED",
                "PR #" + pr.getNumber() + ("APPROVED".equals(verdict) ? " 审核通过" : " 被拒绝"),
                comment, "/repo/" + repo.getId() + "/pr/" + prId);
    }

    // ---------- 合并 ----------

    @Transactional
    public String merge(Long prId) {
        // 行锁住 PR：并发合并只有一个能进入，第二个等待后看到 MERGED 被 assertActive 拒绝
        PullRequest pr = prMapper.selectOne(Wrappers.<PullRequest>lambdaQuery()
                .eq(PullRequest::getId, prId).last("FOR UPDATE"));
        if (pr == null) {
            throw new BizException(404, "PR不存在");
        }
        Repo repo = permissionService.check(pr.getRepoId(), RepoRole.DEVELOPER);
        assertActive(pr);
        boolean isAdmin = permissionService.resolveRole(UserContext.userId(), repo).covers(RepoRole.ADMIN);
        if (!isAdmin && !UserContext.userId().equals(pr.getAuthorId())) {
            throw new BizException(403, "只有作者或管理员可执行合并");
        }
        List<PrReview> reviews = reviewMapper.selectList(Wrappers.<PrReview>lambdaQuery()
                .eq(PrReview::getPrId, prId).orderByDesc(PrReview::getId));
        if (reviews.isEmpty() || !"APPROVED".equals(reviews.get(0).getVerdict())) {
            throw new BizException(400, "需先获得审核通过（最新审核结论为APPROVED）才能合并");
        }
        User user = authService.getById(UserContext.userId());
        PersonIdent ident = new PersonIdent(user.getNickname(),
                user.getEmail() == null || user.getEmail().isBlank()
                        ? user.getUsername() + "@codehub.local" : user.getEmail());
        String message = "Merge PR #" + pr.getNumber() + ": " + pr.getTitle()
                + " (" + pr.getSourceBranch() + " → " + pr.getTargetBranch() + ")";
        var preview = diffService.previewMerge(repo, pr.getSourceBranch(), pr.getTargetBranch());
        String mergeSha;
        GitDiffService.MergePlan plan = null;
        if (preview.alreadyUpToDate()) {
            // 源分支已并入目标（如此前合并成功但DB回滚的残留状态）：补记合并，不造重复合并提交
            mergeSha = preview.targetSha();
        } else {
            if (!preview.clean()) {
                throw new BizException(409, "存在合并冲突，无法自动合并: " + String.join(", ", preview.conflicts()));
            }
            plan = diffService.planMerge(repo, pr.getSourceBranch(), pr.getTargetBranch(), ident, message);
            mergeSha = plan.mergeCommitId().name();
        }
        pr.setStatus("MERGED");
        pr.setMergeSha(mergeSha);
        pr.setMergedBy(UserContext.userId());
        pr.setMergedAt(LocalDateTime.now());
        prMapper.updateById(pr);
        addEvent(prId, "MERGED", mergeSha);
        // Git 引用推进放在DB写入之后：失败则事务回滚，不会出现"分支已合入但PR未记录"
        if (plan != null) {
            diffService.applyMerge(repo, pr.getTargetBranch(), plan, ident, message);
        }
        try {
            notificationService.notifyUsers(participantIds(pr), UserContext.userId(), "PR_MERGED",
                    "PR #" + pr.getNumber() + " 已合并", message,
                    "/repo/" + repo.getId() + "/pr/" + prId);
        } catch (Exception e) {
            log.warn("合并通知发送失败 prId={}", prId, e);
        }
        return mergeSha;
    }

    @Transactional
    public void close(Long prId) {
        PullRequest pr = getPrOrThrow(prId);
        Repo repo = permissionService.check(pr.getRepoId(), RepoRole.GUEST);
        assertActive(pr);
        requireAuthorOrAdmin(pr, repo);
        pr.setStatus("CLOSED");
        prMapper.updateById(pr);
        addEvent(prId, "CLOSED", null);
    }

    @Transactional
    public void reopen(Long prId) {
        PullRequest pr = prMapper.selectOne(Wrappers.<PullRequest>lambdaQuery()
                .eq(PullRequest::getId, prId).last("FOR UPDATE"));
        if (pr == null) {
            throw new BizException(404, "PR不存在");
        }
        Repo repo = permissionService.check(pr.getRepoId(), RepoRole.GUEST);
        if (!"CLOSED".equals(pr.getStatus()) && !"REJECTED".equals(pr.getStatus())) {
            throw new BizException(400, "只有已关闭/已拒绝的PR可以重开");
        }
        requireAuthorOrAdmin(pr, repo);
        // 重开同样受"同分支对只允许一个进行中 PR"约束
        repoMapper.lockForNumber(pr.getRepoId());
        assertNoOpenPrBetween(pr.getRepoId(), pr.getSourceBranch(), pr.getTargetBranch(), pr.getId());
        pr.setStatus("OPEN");
        prMapper.updateById(pr);
        addEvent(prId, "REOPENED", null);
    }

    // ---------- 内部工具 ----------

    /** 匿名可见性读取：无权限与不存在统一返回"PR不存在"，防止私有仓库探测编号存在性 */
    public PullRequest getVisiblePr(Long prId) {
        PullRequest pr = prMapper.selectById(prId);
        if (pr == null) {
            throw new BizException(404, "PR不存在");
        }
        try {
            permissionService.check(pr.getRepoId(), RepoRole.GUEST);
        } catch (BizException e) {
            throw new BizException(404, "PR不存在");
        }
        return pr;
    }

    public PullRequest getPrOrThrow(Long prId) {
        PullRequest pr = prMapper.selectById(prId);
        if (pr == null) {
            throw new BizException(404, "PR不存在");
        }
        return pr;
    }

    /** 同一分支对仅允许一个进行中 PR；excludePrId 用于重开自身时跳过 */
    private void assertNoOpenPrBetween(Long repoId, String sourceBranch, String targetBranch, Long excludePrId) {
        var q = Wrappers.<PullRequest>lambdaQuery()
                .eq(PullRequest::getRepoId, repoId)
                .eq(PullRequest::getSourceBranch, sourceBranch)
                .eq(PullRequest::getTargetBranch, targetBranch)
                .in(PullRequest::getStatus, "OPEN", "REVIEWING");
        if (excludePrId != null) q.ne(PullRequest::getId, excludePrId);
        if (prMapper.selectCount(q) > 0) {
            throw new BizException(400, "相同分支间已存在进行中的PR");
        }
    }

    private void assertActive(PullRequest pr) {
        if (!"OPEN".equals(pr.getStatus()) && !"REVIEWING".equals(pr.getStatus())) {
            throw new BizException(400, "PR已结束（" + pr.getStatus() + "），不可操作");
        }
    }

    private void requireAuthorOrAdmin(PullRequest pr, Repo repo) {
        RepoRole role = permissionService.resolveRole(UserContext.userId(), repo);
        if (!UserContext.userId().equals(pr.getAuthorId()) && (role == null || !role.covers(RepoRole.ADMIN))) {
            throw new BizException(403, "只有作者或管理员可操作");
        }
    }

    private int nextNumber(Long repoId) {
        PullRequest last = prMapper.selectOne(Wrappers.<PullRequest>lambdaQuery()
                .eq(PullRequest::getRepoId, repoId).orderByDesc(PullRequest::getNumber).last("LIMIT 1"));
        return last == null ? 1 : last.getNumber() + 1;
    }

    private void addEvent(Long prId, String type, String detail) {
        PrEvent e = new PrEvent();
        e.setPrId(prId);
        e.setUserId(UserContext.userId());
        e.setType(type);
        e.setDetail(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail);
        eventMapper.insert(e);
    }

    private List<Long> adminIds(Long repoId) {
        return memberMapper.selectList(Wrappers.<RepoMember>lambdaQuery()
                        .eq(RepoMember::getRepoId, repoId)
                        .in(RepoMember::getRole, "OWNER", "ADMIN"))
                .stream().map(RepoMember::getUserId).toList();
    }

    /** 作者 + 评论者 + 审核者 */
    private Set<Long> participantIds(PullRequest pr) {
        Set<Long> ids = new HashSet<>();
        ids.add(pr.getAuthorId());
        commentMapper.selectList(Wrappers.<PrComment>lambdaQuery().eq(PrComment::getPrId, pr.getId()))
                .forEach(c -> ids.add(c.getUserId()));
        reviewMapper.selectList(Wrappers.<PrReview>lambdaQuery().eq(PrReview::getPrId, pr.getId()))
                .forEach(r -> ids.add(r.getReviewerId()));
        return ids;
    }

    private Map<String, Object> briefMap(PullRequest pr) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", pr.getId());
        m.put("repoId", pr.getRepoId());
        m.put("number", pr.getNumber());
        m.put("title", pr.getTitle());
        m.put("sourceBranch", pr.getSourceBranch());
        m.put("targetBranch", pr.getTargetBranch());
        m.put("status", pr.getStatus());
        m.put("createdAt", pr.getCreatedAt());
        m.put("updatedAt", pr.getUpdatedAt());
        m.put("author", authService.userInfoById(pr.getAuthorId()));
        m.put("commentCount", commentMapper.selectCount(Wrappers.<PrComment>lambdaQuery().eq(PrComment::getPrId, pr.getId())));
        return m;
    }

    private List<Map<String, Object>> listReviews(Long prId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (PrReview r : reviewMapper.selectList(Wrappers.<PrReview>lambdaQuery()
                .eq(PrReview::getPrId, prId).orderByAsc(PrReview::getId))) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", r.getId());
            m.put("verdict", r.getVerdict());
            m.put("comment", r.getComment());
            m.put("createdAt", r.getCreatedAt());
            m.put("reviewer", authService.userInfoById(r.getReviewerId()));
            result.add(m);
        }
        return result;
    }

    private List<Map<String, Object>> listEvents(Long prId) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (PrEvent e : eventMapper.selectList(Wrappers.<PrEvent>lambdaQuery()
                .eq(PrEvent::getPrId, prId).orderByAsc(PrEvent::getId))) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", e.getId());
            m.put("type", e.getType());
            m.put("detail", e.getDetail());
            m.put("createdAt", e.getCreatedAt());
            User u = authService.getById(e.getUserId());
            m.put("user", u == null ? null : authService.userInfo(u));
            result.add(m);
        }
        return result;
    }
}