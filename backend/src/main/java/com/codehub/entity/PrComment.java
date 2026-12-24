package com.codehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("pr_comment")
public class PrComment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long prId;
    private Long userId;
    private String content;
    private String filePath;
    private Integer lineNumber;
    private String commitSha;
    private LocalDateTime createdAt;
    @TableLogic
    private Integer deleted;
}