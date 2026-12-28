package com.codehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** AI Agent 任务审计：每次触发一条，trace 记录完整步骤（模型输出/工具调用/工具结果） */
@Data
@TableName("agent_task")
public class AgentTask {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long repoId;
    private Long prId;
    private Long triggerUserId;
    /** PR_REVIEW / COACH_CHAT（教练对话无仓库上下文，repoId/prId 为 NULL） */
    private String scene;
    private String model;
    /** RUNNING / DONE / FAILED */
    private String status;
    private Integer steps;
    private Integer promptTokens;
    private Integer completionTokens;
    private Long resultCommentId;
    private String error;
    /** JSON 数组：每步的模型输出与工具调用轨迹 */
    private String trace;
    private LocalDateTime createdAt;
    private LocalDateTime finishedAt;
}