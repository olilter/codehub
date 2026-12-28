package com.codehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("pr_event")
public class PrEvent {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long prId;
    private Long userId;
    /** CREATED/COMMENTED/AI_COMMENTED/REVIEW_APPROVED/REVIEW_REJECTED/MERGED/CLOSED/REOPENED */
    private String type;
    private String detail;
    private LocalDateTime createdAt;
}