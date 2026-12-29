package com.codehub.service;

import com.codehub.common.BizException;
import com.codehub.dto.DiffDtos.*;
import com.codehub.entity.Repo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.MergeResult;
import org.eclipse.jgit.errors.MissingObjectException;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.diff.RawTextComparator;
import org.eclipse.jgit.lib.*;
import org.eclipse.jgit.merge.MergeStrategy;
import org.eclipse.jgit.merge.ResolveMerger;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.revwalk.filter.RevFilter;
import org.eclipse.jgit.treewalk.AbstractTreeIterator;
import org.eclipse.jgit.treewalk.CanonicalTreeParser;
import org.eclipse.jgit.treewalk.EmptyTreeIterator;
import org.eclipse.jgit.util.io.DisabledOutputStream;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * JGit 差异计算与合并服务。
 * Diff：DiffFormatter 输出统一差异文本，解析为结构化 hunks/lines 供前端逐行渲染。
 * 合并：裸仓库上使用 in-core ResolveMerger 三方合并，先冲突检测后落盘，
 *       不产生工作区，冲突时安全失败。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GitDiffService {
    private final GitBrowseService browseService;

    private static final Pattern HUNK = Pattern.compile("^@@ -(\\d+)(?:,(\\d+))? \\+(\\d+)(?:,(\\d+))? @@.*");

    /** 提交级差异：与其第一父提交比较（根提交与空树比较） */
    public DiffResult diffCommit(Repo repo, String sha) {
        try (Repository repository = browseService.open(repo); RevWalk rw = new RevWalk(repository)) {
            RevCommit commit = rw.parseCommit(ObjectId.fromString(sha));
            AbstractTreeIterator oldIter;
            String baseRef;
            if (commit.getParentCount() > 0) {
                RevCommit parent = rw.parseCommit(commit.getParent(0).getId());
                oldIter = treeParser(repository, parent.getTree().getId());
                baseRef = parent.name();
            } else {
                oldIter = new EmptyTreeIterator();
                baseRef = "(empty)";
            }
            return computeDiff(repository, oldIter, treeParser(repository, commit.getTree().getId()),
                    baseRef, commit.name(), commit.name());
        } catch (IllegalArgumentException | MissingObjectException e) {
            throw new BizException(404, "提交不存在: " + sha);
        } catch (IOException e) {
            log.error("计算提交差异失败 repoId={} sha={}", repo.getId(), sha, e);
            throw new BizException(500, "计算提交差异失败，请重试");
        }
    }

    /** 分支级差异：从两分支合并基（merge-base）到源分支头，即PR将引入的变更 */
    public DiffResult diffBranches(Repo repo, String baseBranch, String headBranch) {
        return diffBranches(repo, baseBranch, headBranch, false);
    }

    /** direct=true 时跳过 merge-base，直接比较两个引用的快照（星图双星对比用） */
    public DiffResult diffBranches(Repo repo, String baseBranch, String headBranch, boolean direct) {
        try (Repository repository = browseService.open(repo); RevWalk rw = new RevWalk(repository)) {
            ObjectId baseId = browseService.resolveCommit(repository, baseBranch);
            ObjectId headId = browseService.resolveCommit(repository, headBranch);
            ObjectId mergeBase = direct ? null : findMergeBase(rw, baseId, headId);
            ObjectId diffBase = mergeBase != null ? mergeBase : baseId;
            RevCommit baseCommit = rw.parseCommit(diffBase);
            RevCommit headCommit = rw.parseCommit(headId);
            return computeDiff(repository,
                    treeParser(repository, baseCommit.getTree().getId()),
                    treeParser(repository, headCommit.getTree().getId()),
                    baseBranch, headBranch, headId.name());
        } catch (IOException e) {
            log.error("计算分支差异失败 repoId={} base={} head={}", repo.getId(), baseBranch, headBranch, e);
            throw new BizException(500, "计算分支差异失败，请重试");
        }
    }

    public ObjectId findMergeBase(RevWalk rw, ObjectId a, ObjectId b) throws IOException {
        rw.reset();
        rw.setRevFilter(RevFilter.MERGE_BASE);
        rw.markStart(rw.parseCommit(a));
        rw.markStart(rw.parseCommit(b));
        RevCommit base = rw.next();
        return base == null ? null : base.getId();
    }

    /** 合并预检：in-core三方合并演练，不落盘。返回是否可干净合并及冲突文件 */
    public MergePreview previewMerge(Repo repo, String sourceBranch, String targetBranch) {
        try (Repository repository = browseService.open(repo); RevWalk rw = new RevWalk(repository)) {
            ObjectId sourceId = browseService.resolveCommit(repository, sourceBranch);
            ObjectId targetId = browseService.resolveCommit(repository, targetBranch);
            RevCommit source = rw.parseCommit(sourceId);
            RevCommit target = rw.parseCommit(targetId);
            ResolveMerger merger = (ResolveMerger) MergeStrategy.RECURSIVE.newMerger(repository, true);
            boolean clean = merger.merge(target, source);
            List<String> conflicts = clean ? List.of() : merger.getUnmergedPaths();
            boolean alreadyUpToDate = rw.isMergedInto(source, target);
            return new MergePreview(clean, alreadyUpToDate, conflicts, sourceId.name(), targetId.name());
        } catch (IOException e) {
            log.error("合并预检失败 repoId={}", repo.getId(), e);
            throw new BizException(500, "合并预检失败，请重试");
        }
    }

    /**
     * 合并第一阶段：in-core 三方合并并写入合并提交对象，但不推进分支引用。
     * 调用方可先完成数据库写入，再执行 applyMerge；任一步失败都不会留下"引用已推进但记录未更新"的脏状态。
     * 未应用引用的合并提交对象是无害的悬空对象，会被 git gc 回收。
     */
    public MergePlan planMerge(Repo repo, String sourceBranch, String targetBranch,
                               PersonIdent committer, String message) {
        try (Repository repository = browseService.open(repo); RevWalk rw = new RevWalk(repository)) {
            ObjectId sourceId = browseService.resolveCommit(repository, sourceBranch);
            ObjectId targetId = browseService.resolveCommit(repository, targetBranch);
            RevCommit source = rw.parseCommit(sourceId);
            RevCommit target = rw.parseCommit(targetId);

            ResolveMerger merger = (ResolveMerger) MergeStrategy.RECURSIVE.newMerger(repository, true);
            if (!merger.merge(target, source)) {
                throw new BizException(409, "存在合并冲突，无法自动合并: " + String.join(", ", merger.getUnmergedPaths()));
            }
            CommitBuilder cb = new CommitBuilder();
            cb.setTreeId(merger.getResultTreeId());
            cb.setParentIds(targetId, sourceId);
            cb.setAuthor(committer);
            cb.setCommitter(committer);
            cb.setMessage(message);
            ObjectId mergeCommitId;
            try (ObjectInserter inserter = repository.newObjectInserter()) {
                mergeCommitId = inserter.insert(cb);
                inserter.flush();
            }
            return new MergePlan(mergeCommitId, targetId);
        } catch (IOException e) {
            log.error("执行合并失败 repoId={} {}→{}", repo.getId(), sourceBranch, targetBranch, e);
            throw new BizException(500, "执行合并失败，请重试");
        }
    }

    /** 合并第二阶段：推进目标分支引用。带期望旧值，并发推送导致目标分支前进时失败。 */
    public void applyMerge(Repo repo, String targetBranch, MergePlan plan,
                           PersonIdent committer, String message) {
        try (Repository repository = browseService.open(repo)) {
            RefUpdate ru = repository.updateRef(Constants.R_HEADS + targetBranch);
            ru.setExpectedOldObjectId(plan.targetId());
            ru.setNewObjectId(plan.mergeCommitId());
            ru.setRefLogIdent(committer);
            ru.setRefLogMessage("merge: " + message, false);
            RefUpdate.Result result = ru.update();
            // 期望旧值已保证非强推，FORCED 说明语义异常，不能当成功
            if (result != RefUpdate.Result.FAST_FORWARD && result != RefUpdate.Result.NEW
                    && result != RefUpdate.Result.NO_CHANGE) {
                throw new BizException(409, "目标分支已更新，合并失败(" + result + ")，请刷新后重试");
            }
        } catch (IOException e) {
            log.error("更新分支引用失败 repoId={} branch={}", repo.getId(), targetBranch, e);
            throw new BizException(500, "更新分支引用失败，请重试");
        }
    }

    public record MergePlan(ObjectId mergeCommitId, ObjectId targetId) {}

    public record MergePreview(boolean clean, boolean alreadyUpToDate,
                               List<String> conflicts, String sourceSha, String targetSha) {}

    // ---------- 内部工具 ----------

    private CanonicalTreeParser treeParser(Repository repository, ObjectId treeId) throws IOException {
        CanonicalTreeParser p = new CanonicalTreeParser();
        try (ObjectReader reader = repository.newObjectReader()) {
            p.reset(reader, treeId);
        }
        return p;
    }

    private DiffResult computeDiff(Repository repository, AbstractTreeIterator oldIter,
                                   AbstractTreeIterator newIter, String baseRef, String headRef, String headSha) throws IOException {
        List<FileDiff> files = new ArrayList<>();
        int totalAdd = 0, totalDel = 0;
        try (DiffFormatter formatter = new DiffFormatter(DisabledOutputStream.INSTANCE)) {
            formatter.setRepository(repository);
            formatter.setDiffComparator(RawTextComparator.DEFAULT);
            formatter.setDetectRenames(true);
            List<DiffEntry> entries = formatter.scan(oldIter, newIter);
            for (DiffEntry entry : entries) {
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                try (DiffFormatter fileFormatter = new DiffFormatter(buf)) {
                    fileFormatter.setRepository(repository);
                    fileFormatter.setDetectRenames(true);
                    fileFormatter.format(entry);
                }
                String text = buf.toString(StandardCharsets.UTF_8);
                ParsedFile parsed = parseUnifiedDiff(text);
                files.add(new FileDiff(
                        entry.getOldPath().equals("/dev/null") ? null : entry.getOldPath(),
                        entry.getNewPath().equals("/dev/null") ? null : entry.getNewPath(),
                        entry.getChangeType().name(),
                        parsed.additions, parsed.deletions, parsed.hunks));
                totalAdd += parsed.additions;
                totalDel += parsed.deletions;
            }
        }
        return new DiffResult(baseRef, headRef, headSha, files.size(), totalAdd, totalDel, files);
    }

    private record ParsedFile(List<DiffHunk> hunks, int additions, int deletions) {}

    /** 解析统一差异文本为结构化行列表 */
    private ParsedFile parseUnifiedDiff(String text) {
        List<DiffHunk> hunks = new ArrayList<>();
        int additions = 0, deletions = 0;
        List<DiffLine> lines = null;
        int oldStart = 0, oldCount = 0, newStart = 0, newCount = 0;
        int oldLine = 0, newLine = 0;
        for (String raw : text.split("\n", -1)) {
            Matcher m = HUNK.matcher(raw);
            if (m.matches()) {
                if (lines != null) {
                    hunks.add(new DiffHunk(oldStart, oldCount, newStart, newCount, lines));
                }
                oldStart = Integer.parseInt(m.group(1));
                oldCount = m.group(2) == null ? 1 : Integer.parseInt(m.group(2));
                newStart = Integer.parseInt(m.group(3));
                newCount = m.group(4) == null ? 1 : Integer.parseInt(m.group(4));
                oldLine = oldStart;
                newLine = newStart;
                lines = new ArrayList<>();
                continue;
            }
            if (lines == null) continue; // 文件头部分
            if (raw.startsWith("+")) {
                lines.add(new DiffLine("ADD", null, newLine++, raw.substring(1)));
                additions++;
            } else if (raw.startsWith("-")) {
                lines.add(new DiffLine("DELETE", oldLine++, null, raw.substring(1)));
                deletions++;
            } else if (raw.startsWith(" ")) {
                lines.add(new DiffLine("CONTEXT", oldLine++, newLine++, raw.substring(1)));
            }
            // 其余（\ No newline at end of file 等）忽略
        }
        if (lines != null) {
            hunks.add(new DiffHunk(oldStart, oldCount, newStart, newCount, lines));
        }
        return new ParsedFile(hunks, additions, deletions);
    }
}