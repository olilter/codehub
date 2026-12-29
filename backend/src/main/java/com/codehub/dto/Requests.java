package com.codehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 请求体定义：长度上限与 schema.sql 列宽对齐，超长在参数校验层拦截而非落到数据库 500 */
public class Requests {

    public record RegisterReq(@NotBlank @Size(max = 50) String username,
                              @NotBlank @Size(max = 64) String password,
                              @Size(max = 50) String nickname,
                              @Size(max = 100) String email) {}

    public record LoginReq(@NotBlank @Size(max = 50) String username, @NotBlank @Size(max = 64) String password) {}

    public record CreateRepoReq(@NotBlank @Size(max = 100) String name,
                                @Size(max = 500) String description,
                                Boolean isPublic, Boolean initReadme) {}

    public record UpdateRepoReq(@Size(max = 500) String description, Integer visibility,
                                @Size(max = 100) String defaultBranch) {}

    public record AddMemberReq(@NotBlank @Size(max = 50) String username, @NotBlank @Size(max = 20) String role) {}

    public record UpdateMemberReq(@NotBlank @Size(max = 20) String role) {}

    public record CreateBranchReq(@NotBlank @Size(max = 100) String name, @Size(max = 100) String fromRef) {}

    public record CreateTagReq(@NotBlank @Size(max = 100) String name, @Size(max = 100) String fromRef) {}

    public record CreatePrReq(@NotBlank @Size(max = 200) String title,
                              @Size(max = 20000) String description,
                              @NotBlank @Size(max = 100) String sourceBranch,
                              @NotBlank @Size(max = 100) String targetBranch) {}

    public record PrCommentReq(@NotBlank @Size(max = 20000) String content,
                               @Size(max = 500) String filePath,
                               Integer lineNumber,
                               @Size(max = 40) String commitSha,
                               @Size(max = 10) String side) {}

    public record ReviewReq(@NotBlank @Size(max = 20) String verdict, @Size(max = 20000) String comment) {}

    public record CreateIssueReq(@NotBlank @Size(max = 200) String title,
                                 @Size(max = 20000) String content,
                                 Long assigneeId) {}

    public record AssignReq(Long assigneeId) {}

    public record StatusReq(@NotBlank @Size(max = 20) String status) {}

    public record ContentReq(@NotBlank @Size(max = 20000) String content) {}
}
