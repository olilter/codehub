package com.codehub.dto;

import java.util.List;

/** 差异计算结构化输出，前端据此渲染逐行对比视图 */
public class DiffDtos {

    /** type: CONTEXT / ADD / DELETE */
    public record DiffLine(String type, Integer oldLine, Integer newLine, String text) {}

    public record DiffHunk(int oldStart, int oldCount, int newStart, int newCount, List<DiffLine> lines) {}

    /** changeType: ADD / MODIFY / DELETE / RENAME / COPY */
    public record FileDiff(String oldPath, String newPath, String changeType,
                           int additions, int deletions, List<DiffHunk> hunks) {}

    public record DiffResult(String baseRef, String headRef, String headSha, int fileCount,
                             int additions, int deletions, List<FileDiff> files) {}
}