package com.codehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("repo")
public class Repo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private Long ownerId;
    private String description;
    /** 0私有 1公开 */
    private Integer visibility;
    private String defaultBranch;
    private String diskPath;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    /** 0=未删除；删除时写入自身id，避免同名多次删除撞唯一键 */
    @TableLogic
    private Long deleted;
}