package com.codehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("repo_member")
public class RepoMember {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long repoId;
    private Long userId;
    /** OWNER/ADMIN/DEVELOPER/GUEST */
    private String role;
    private LocalDateTime createdAt;
}