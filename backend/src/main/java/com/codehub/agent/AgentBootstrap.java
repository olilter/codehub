package com.codehub.agent;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codehub.entity.User;
import com.codehub.mapper.UserMapper;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 启动初始化：
 * 1. 兼容存量库，自动补建 agent_task 审计表（schema.sql 同步收录 DDL）；
 * 2. 确保内置 AI 账号 codehub-ai 存在（随机密码，不可登录，仅作为评论/事件身份）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentBootstrap implements ApplicationRunner {
    public static final String AI_USERNAME = "codehub-ai";

    private final JdbcTemplate jdbcTemplate;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Getter
    private volatile Long aiUserId;

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS agent_task (
                  id BIGINT AUTO_INCREMENT PRIMARY KEY,
                  repo_id BIGINT DEFAULT NULL,
                  pr_id BIGINT DEFAULT NULL,
                  trigger_user_id BIGINT NOT NULL,
                  scene VARCHAR(30) NOT NULL DEFAULT 'PR_REVIEW',
                  model VARCHAR(100) DEFAULT NULL,
                  status VARCHAR(20) NOT NULL COMMENT 'RUNNING/DONE/FAILED',
                  steps INT NOT NULL DEFAULT 0,
                  prompt_tokens INT NOT NULL DEFAULT 0,
                  completion_tokens INT NOT NULL DEFAULT 0,
                  result_comment_id BIGINT DEFAULT NULL,
                  error VARCHAR(1000) DEFAULT NULL,
                  trace MEDIUMTEXT COMMENT 'JSON步骤轨迹',
                  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  finished_at DATETIME DEFAULT NULL,
                  KEY idx_pr (pr_id),
                  KEY idx_repo (repo_id)
                ) ENGINE=InnoDB COMMENT='AI Agent任务审计'
                """);
        // 存量库迁移：COACH_CHAT 场景无仓库/PR 上下文，repo_id/pr_id 需允许 NULL
        String nullable = jdbcTemplate.queryForObject("""
                SELECT IS_NULLABLE FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'agent_task' AND COLUMN_NAME = 'repo_id'
                """, String.class);
        if ("NO".equals(nullable)) {
            jdbcTemplate.execute("ALTER TABLE agent_task MODIFY repo_id BIGINT DEFAULT NULL, MODIFY pr_id BIGINT DEFAULT NULL");
        }
        migrateLegacySchema();
        User ai = userMapper.selectOne(Wrappers.<User>lambdaQuery().eq(User::getUsername, AI_USERNAME));
        if (ai == null) {
            ai = new User();
            ai.setUsername(AI_USERNAME);
            ai.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
            ai.setNickname("AI 助教");
            ai.setEmail("ai@codehub.local");
            userMapper.insert(ai);
            log.info("已创建内置 AI 账号 {} (id={})", AI_USERNAME, ai.getId());
        }
        aiUserId = ai.getId();
    }

    /** 存量库列级迁移：v2.1.0 的 pr_comment.side 与 repo.deleted 类型，幂等可重复执行 */
    private void migrateLegacySchema() {
        String hasSide = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'pr_comment' AND COLUMN_NAME = 'side'
                """, Integer.class) > 0 ? "Y" : "N";
        if ("N".equals(hasSide)) {
            jdbcTemplate.execute("ALTER TABLE pr_comment ADD COLUMN side VARCHAR(10) DEFAULT NULL "
                    + "COMMENT '行级评论:OLD删除行(旧行号)/NEW新行(新行号)' AFTER file_path");
            log.info("存量库迁移：已为 pr_comment 补充 side 列");
        }
        String deletedType = jdbcTemplate.queryForObject("""
                SELECT DATA_TYPE FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'repo' AND COLUMN_NAME = 'deleted'
                """, String.class);
        if (deletedType != null && !"bigint".equalsIgnoreCase(deletedType)) {
            // 先把历史 deleted=1 的行改写为自身 id，避免改类型/唯一键时同名多次删除冲突
            jdbcTemplate.execute("UPDATE repo SET deleted = id WHERE deleted <> 0");
            jdbcTemplate.execute("ALTER TABLE repo MODIFY COLUMN deleted BIGINT NOT NULL DEFAULT 0 "
                    + "COMMENT '0未删除,删除时写入自身id避免同名唯一键冲突'");
            log.info("存量库迁移：repo.deleted 已改为 BIGINT");
        }
    }
}