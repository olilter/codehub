package com.codehub.dto;

import java.util.List;

/** 代码浏览相关结构化输出 */
public class BrowseDtos {

    public record TreeEntry(String name, String path, String type, long size) {}

    public record BlobContent(String path, long size, boolean binary, String content, String encoding) {}

    public record CommitInfo(String sha, String shortSha, String message, String shortMessage,
                             String authorName, String authorEmail, long time,
                             List<String> parentShas) {}

    public record BranchInfo(String name, String sha, boolean isDefault) {}

    public record TagInfo(String name, String sha, String message) {}

    public record CommitGraph(List<CommitInfo> commits, List<BranchInfo> branches,
                              List<TagInfo> tags, boolean truncated) {}
}