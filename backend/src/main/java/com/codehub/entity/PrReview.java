package com.codehub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("pr_review")
public class PrReview {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long prId;
    private Long reviewerId;
    /** APPROVED/REJECTED */
    private String verdict;
    private String comment;
    private LocalDateTime createdAt;
}