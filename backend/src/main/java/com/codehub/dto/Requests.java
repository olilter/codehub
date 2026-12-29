package com.codehub.dto;

import jakarta.validation.constraints.NotBlank;

/** 请求体定义 */
public class Requests {

    public record RegisterReq(@NotBlank String username, @NotBlank String password, String nickname, String email) {}

    public record LoginReq(@NotBlank String username, @NotBlank String password) {}

    public record CreateRepoReq(@NotBlank String name, String description,
                                Boolean isPublic, Boolean initReadme) {}

    public record UpdateRepoReq(String description, Integer visibility, String defaultBranch) {}

    public record AddMemberReq(@NotBlank String username, @NotBlank String role) {}

    public record UpdateMemberReq(@NotBlank String role) {}

    public record CreateBranchReq(@NotBlank String name, String fromRef) {}

    public record CreateTagReq(@NotBlank String name, String fromRef) {}

    public record CreatePrReq(@NotBlank String title, String description,
                              @NotBlank String sourceBranch, @NotBlank String targetBranch) {}

    public record PrCommentReq(@NotBlank String content, String filePath, Integer lineNumber, String commitSha, String side) {}

    public record ReviewReq(@NotBlank String verdict, String comment) {}

    public record CreateIssueReq(@NotBlank String title, String content, Long assigneeId) {}

    public record AssignReq(Long assigneeId) {}

    public record StatusReq(@NotBlank String status) {}

    public record ContentReq(@NotBlank String content) {}
}