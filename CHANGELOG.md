# Changelog

本项目版本记录。格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/)。

## [2.2.0] - 2026-12-29

### 安全
- Git Smart HTTP：Basic 认证失败单 IP 限流（5 分钟 20 次）；错误凭证直接 401，不再降级为匿名继续
- 登录在用户不存在时也执行一次 BCrypt 比对，抹平响应时间；注册改唯一键兜底（并发同名不再 500）
- JWT 模板占位值不再可用（示例文件去默认值 + JwtUtil 拒绝占位符）；每次请求校验用户仍存在（注销即失效）
- PR/Issue 读接口"无权限"与"不存在"返回一致，防私有仓库编号探测；MCP GET/DELETE 补认证、错误不回传内部异常
- CORS 限定 Authorization/Content-Type；后端补 CSP（default-src 'none'）；教练/AI 评审加单用户频率限制与空闲清理
- disk_path 解析校验不逃逸仓库根目录；normalizePath 改分段严格校验（放行 foo..bar 等合法文件名）

### 修复
- 创建仓库改为先写库再建目录（插入失败不留磁盘残留，Git 初始化失败清理目录并回滚）
- 删除仓库的目录归档移到事务提交后；切换默认分支先更新库再同步 HEAD，失败回滚保持一致
- PR 合并加行锁防并发；同分支对查重移到取号锁后，重开同样受查重约束
- 通知写入失败不再回滚评论/指派等业务事务；用户注销后 PR/Issue 载荷不再空指针
- 统计不再吞 Git 异常（目录缺失报错而非显示 0）、贡献者按邮箱去重、工作台排除已删除仓库
- 坏 JSON/缺参/类型错误/字段超长统一返回 400（不再 500）；上传超限返回 413
- 网页提交上限与 HTTP multipart 配置对齐（5 文件 × 10MB / 请求 55MB）；同批路径冲突（a 与 a/b）拦截
- AI 工具 diff 在源分支删除后回退发起时快照；提交列表多返回 1 条修正；无效 SHA 差异返回 404
- CREATE_REPO 操作日志回填 repo_id；Issue 评论补删除接口与前端按钮
- 前端：401 时同步清空 Pinia；设置/日志页直链访问加角色守卫；PR/Issue/统计加载失败显示错误卡片不再死转圈；确认框取消不再抛未处理异常；登录注册加前端校验；v-html 回退转义补引号

### 工程
- 新增 Maven Wrapper（mvnw，自动下载 3.9.9）、GitHub Actions CI（后端单测 + 前端 lint/build）
- 后端首批单元测试（JwtUtil / 仓库路径校验 / normalizePath，9 例）；前端接入 ESLint
- AgentBootstrap 启动自动迁移存量库（pr_comment.side、repo.deleted→BIGINT）+ 独立升级 SQL
- JGit 7.1.0→7.1.1；README/CHANGELOG/AGENTS.md 与配置模板校正；演示账号提供 `scripts/seed-demo.sh` 一键种子

## [2.1.0] - 2026-12-29

### 安全
- JWT 密钥、数据库口令移出仓库（`backend/config/secrets-local.yml` / 环境变量），JWT 有效期 72h→24h，密钥未配置时启动即失败
- 统计接口不再返回操作日志（用户名/IP/请求参数）；对外用户信息剥离邮箱
- CORS 从通配符收紧为本地前端开发源
- 登录/注册单 IP 限流（20 次/分钟）；注册密码下限 6→8 位；注册错误不再明示用户名存在
- 未分类异常不再回传内部消息；应用日志 debug→info；操作日志参数脱敏截断
- Git 通道统一"仓库不存在或无权访问"错误，杜绝私有仓库存在性探测
- 建仓响应不再携带 diskPath；新增基础安全响应头（nosniff/DENY/Referrer-Policy，开发态含 CSP）
- 修复 SSE 异步请求 ThreadLocal 身份泄漏（匿名请求可能携带上一用户身份）

### 修复
- Issue 取消指派/重开：null 字段显式写入（MyBatis-Plus updateById 忽略 null）
- 超长评论（>500 字）不再因通知字段拖垮整笔事务
- PR 合并两阶段化（建提交→写库→推进引用）+ 幂等补记，杜绝 Git/DB 不一致与重复合并提交
- 公开仓库匿名浏览与匿名 clone 打通；Git 推送默认分支禁删/禁强推
- 统计总提交数/贡献者改为全仓库完整遍历；PR/Issue 操作日志补齐 repo_id
- PR/Issue 并发取号：行锁串行 + READ_COMMITTED + 冲突重试
- 行级评论版本锚定（side + headSha）：删除行评论可渲染，过期评论转讨论区"历史版本"
- 源分支被删的 PR：diff 回退发起时快照；页面加载独立容错
- 关闭/重开/删除仓库按钮可见性与后端权限对齐；>2MB 预览友好提示；仓库加载失败不再死转圈
- 仓库删除归档磁盘目录，同名可重建且不撞唯一键
- 教练真实停止（代际令牌）；AI 初审失败不再永久 409
- 设置页切换默认分支同步裸仓库 HEAD 并校验分支存在（clone 检出与网页一致）
- AI 初审触发改 GET→POST（写操作语义）

### 工程
- Spring Boot 3.2.5→3.2.12（3.2 线最终补丁）；前后端版本号统一 2.1.0
- 新增 README、CHANGELOG、LICENSE、私密配置示例模板
- 44 项接口/Git 自动化实测 + 浏览器 UI 冒烟全过

## [2.0.0] - 2026-12-29

### 新增
- AI 评审 Agent：手写 ReAct 循环 + 工具调用（diff/读文件/提交历史/合并预检），SSE 直播，意见以 codehub-ai 身份落评论区，不参与状态机
- MCP Server：只读工具对外暴露仓库/PR/Diff 上下文
- Git 教练对话：知识库 RAG 问答，会话历史服务端内存隔离，全程审计
- AI key 移出仓库（环境变量/本地配置）

## [1.2.0] - 2026-12-26

### 新增
- 网页文件提交（上传/拖拽/新建/编辑/删除，in-core 真实提交）
- 星图工作台（全屏深空场景、节点操作、双星对比、PR 评审连线）
- 两轮前端设计打磨（整行可点、timeAgo、头像补齐、Diff 评论锚定交互修正）

## [1.1.0] - 2026-12-25

### 新增
- 提交图谱/星图视图（`GET /code/graph` + CommitGraph 组件：泳道布局、恒星节点、光丝连线）
- 视觉系统升级：Lucide 图标集（unplugin-icons 构建期编译）+ Logo/卡片/按钮质感重构

## [1.0.0] - 2026-12-24（对应 git 标签 v1.0）

### 新增
- 核心平台：认证、仓库管理、Git Smart HTTP、代码浏览、Diff 可视化、PR 评审状态机、in-core 合并、RBAC、Issue、操作日志、统计看板、站内通知、新手指引、提交星图