package com.codehub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codehub.common.BizException;
import com.codehub.entity.Notification;
import com.codehub.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationMapper notificationMapper;

    /** 给多个接收人发通知（自动去重、跳过触发者本人）。通知失败只记日志，不回滚业务事务 */
    public void notifyUsers(Collection<Long> userIds, Long excludeUserId, String type,
                            String title, String content, String link) {
        Set<Long> targets = new HashSet<>(userIds);
        targets.remove(excludeUserId);
        targets.remove(null);
        for (Long uid : targets) {
            try {
                Notification n = new Notification();
                n.setUserId(uid);
                n.setType(type);
                n.setTitle(truncate(title, 200));
                // notification.content 是 VARCHAR(500)，评论正文是 TEXT，不截断会导致整笔事务回滚
                n.setContent(truncate(content, 500));
                n.setLink(link);
                n.setIsRead(0);
                notificationMapper.insert(n);
            } catch (Exception e) {
                log.warn("通知写入失败 userId={} type={}", uid, type, e);
            }
        }
    }

    private static String truncate(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) : s;
    }

    public List<Notification> list(Long userId, boolean unreadOnly, int limit) {
        var q = Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId)
                .orderByDesc(Notification::getId)
                .last("LIMIT " + Math.min(Math.max(limit, 1), 100));
        if (unreadOnly) {
            q.eq(Notification::getIsRead, 0);
        }
        return notificationMapper.selectList(q);
    }

    public long unreadCount(Long userId) {
        return notificationMapper.selectCount(Wrappers.<Notification>lambdaQuery()
                .eq(Notification::getUserId, userId).eq(Notification::getIsRead, 0));
    }

    public void markRead(Long userId, Long id) {
        Notification n = notificationMapper.selectById(id);
        if (n == null || !n.getUserId().equals(userId)) {
            throw new BizException(404, "通知不存在");
        }
        n.setIsRead(1);
        notificationMapper.updateById(n);
    }

    public void markAllRead(Long userId) {
        Notification update = new Notification();
        update.setIsRead(1);
        notificationMapper.update(update, Wrappers.<Notification>lambdaUpdate()
                .eq(Notification::getUserId, userId).eq(Notification::getIsRead, 0));
    }
}