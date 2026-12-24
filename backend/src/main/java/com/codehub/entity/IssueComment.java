package com.codehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("issue_comment")
public class IssueComment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long issueId;
    private Long userId;
    private String content;
    private LocalDateTime createdAt;
    @TableLogic
    private Integer deleted;
}