# Changelog

本项目版本记录。格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/)。

## [2.3.0] - 2026-12-30

### 设计
- 配色重构为「中性石墨黑 + 单一孔雀青（松石绿）」：`style.css` 令牌整体替换（`--primary #2bb8a8`、`--primary-action #0c7c70`、`--bg #0a0b0d`、`--card #16171b` 等），新增 `--*-rgb` 半透明令牌与 `--code-fg/--danger-soft/--diff-add-rgb`；卡片改纯面去径向渐变，按钮去除扩散外发光
- 工作台（Dashboard）重做为编辑式双栏布局：报头 + 仓库索引列表 + 右侧 288px 概览/新手路径侧栏；仓库标识由蓝色首字母头像改为主题色 FolderGit2 徽记
- 提交图谱重构：去星空/星云/流星/流光/恒星，删除 `starSky.js`，改为静态线框 + 低饱和泳道 + 点阵画布；节点可自由拖动、连线实时重算平滑贝塞尔、画布范围跟随可视区域、支持重置布局
- 信息架构调整：星图更名为「提交图谱」，入口从分支页移除并挪到「提交」页签旁；路由 `/repo/:id/graph` 保持不变
- Guide / Coach / StatsView / CodeView / Login 等模块旧靛蓝/亮青硬编码清理为设计令牌与语义色；统一 `transition` 显式属性，补齐 `prefers-reduced-motion` 与 hover 指针门控
- 设计契约同步：更新 `DESIGN.md`（配色、工作台、提交图谱画布、Logo 双渐变、可接受例外）与 `design.qa.yaml` 债务阈值说明；同步 `AGENTS.md`

### 性能
- 代码浏览改用 `highlight.js/lib/core` 按需注册 20 种常见语言（原全量约 190 种）：CodeView 分包 1.02MB → 126KB（gzip 36KB）
- 统计看板改用 `echarts/core` 按需注册 Line/Pie/Grid/Tooltip/Legend/Canvas：StatsView 分包 1.04MB → 505KB（gzip 171KB）

### 工程
- 新增字号/圆角/间距 CSS 变量阶梯（`--text-*`、`--radius-*`、`--space-*`）并在全局样式、Dashboard、Guide、Coach、CommitGraph 等核心页面落地
- ESLint 启用 `vue/attributes-order`、`vue/require-default-prop`、`vue/require-prop-types`、`vue/no-template-shadow` 并修复全部属性顺序告警
- 新增前端单测（`node --test`，`utils/format.test.js` 5 例）并接入 CI 的 Test 步骤
- 刷新 design-debt 与 design-md 审计报告（design-debt 发现数 916→791，px 魔法数 696→571；design-md 0 发现）

### 修复
- CodeView 及 Notification/Branches/CommitDetail/Members/PrList/IssueList/Dashboard/Commits/PrCreate/Settings/Logs 等页面异步加载补 try/catch，消除未捕获的 Promise 拒绝
- 提交图谱时间格式化复用 `utils/format.js` 的 `timeAgo/fmtTime`，移除重复实现

## [2.2.1] - 2026-12-29

### 设计
- 新增 `DESIGN.md` 设计契约与 `design.qa.yaml`（Design Review 配置），`.design-qa/` 本地产物加入 gitignore
- 移动端适配：顶栏窄屏收起次要文字为图标、仓库头部与评论/时间线自动换行；PR/任务/提交/分支/成员/日志表格按视口折叠次要列并在主列补充元信息；全 19 路由 390/768 宽度无横向溢出
- 无障碍：新增 `<main>` 地标与页面级 `h1`、统一标题层级；下拉框与图标按钮补可访问名称；通知徽章与单选按钮激活态改用达标对比度配色；星图滚动区可键盘聚焦；19 路由 axe 扫描 0 违规
- 视觉收口：移除工作台重复“新建仓库”按钮与代码页重复分支名；新增 `.section-title` / `.card-title` / `.page-title` / `.state-card` 与 `--primary-action`、`--danger` 等语义 token
- 修复：通知徽章背景因 `--danger` 变量缺失显示为透明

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