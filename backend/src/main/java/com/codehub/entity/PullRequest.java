package com.codehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("pull_request")
public class PullRequest {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long repoId;
    private Integer number;
    private String title;
    private String description;
    private String sourceBranch;
    private String targetBranch;
    private String sourceSha;
    /** OPEN/REVIEWING/MERGED/REJECTED/CLOSED */
    private String status;
    private Long authorId;
    private String mergeSha;
    private Long mergedBy;
    private LocalDateTime mergedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}