# CodeHub 项目指令（AGENTS.md）

> 本文件是项目的持久上下文，AI 助手开始工作前应先阅读。最后更新：2026-12-24。
> 与用户交流使用中文。修改代码前先核对第五节"已踩过的坑"，避免重复犯错。

## 一、项目背景

- **毕设题目**：基于 Spring Boot 与 JGit 的轻量级代码托管与代码评审平台设计与实现
- **任务书原件**：`C:\Users\25234\Desktop\任务书-代码托管与代码评审平台.docx`（已提交，不可改范围）
- **定位**：私有化部署的"小 GitHub"，面向高校课程设计/小型团队。核心卖点：JGit 集成、Git 语义 Web 化、Diff 可视化、PR 评审状态机、仓库级 RBAC（任务书明确"重点不在普通 CRUD"）
- **关键时间节点**：开题报告 2027-01-22 前；中期检查 2027-02-26 前（核心功能必须可演示）；论文初稿 2027-04-30；答辩 2027-05-14~27

## 二、项目位置与环境

- **项目唯一副本**：`E:\IDEA\codehub`（Documents 下的旧副本已删除，勿再引用旧路径）
- **技术栈**：Spring Boot 3.2.5 + JGit 7.1 + MyBatis-Plus 3.5.6 + MySQL 5.7 + JWT(jjwt) + Vue 3 + Vite 6 + Element Plus + Pinia + ECharts + highlight.js
- **环境**：
  - JDK 17：`C:\Program Files\Java\jdk-17`（IDEA 中 SDK 名为 "17"）
  - Maven 3.9.9：`E:\IDEA\codehub\tools\apache-maven-3.9.9`（阿里云镜像配置 `tools\settings.xml`）
  - MySQL 5.7：本机服务 MySQL57 自启，localhost:3306，**root / 123456**，数据库名 **codehub**（11 张表）
  - Node 24 + npm（前端依赖用 npmmirror 镜像安装）
  - IDEA 2025.2.3：`E:\IntelliJ IDEA 2025.2.3`（机器上另有 OpenJDK 25，**本项目必须用 JDK 17**）
- **目录**：`backend/`（Spring Boot）、`frontend/`（Vue）、`data/repos/`（Git 裸仓库存储）、`tools/`（Maven+镜像配置）
- **GitHub 远程仓库**：https://github.com/olilter/codehub.git（main 分支，已关联 origin）。本仓库 git 身份：olilter / olilter@users.noreply.github.com（全局也已配置）。`.gitignore` 排除 node_modules/target/dist/.idea/data/repos/Maven 安装包。改完代码 commit + push 即可同步；普通 push 只追加不覆盖历史

## 三、启动方式

```bash
# 后端（端口 8080）
cd E:\IDEA\codehub\backend
..\tools\apache-maven-3.9.9\bin\mvn -s ..\tools\settings.xml spring-boot:run
# 前端（端口 5173，代理 /api 和 /git 到 8080）
cd E:\IDEA\codehub\frontend
npm run dev
```

- IDEA 启动：打开 `E:\IDEA\codehub\backend`，SDK 选 17，运行 `CodeHubApplication`；working directory 保持 backend 默认值（仓库路径是相对路径 `../data/repos`）
- 访问 http://localhost:5173
- **测试账号**：alice / alice123（demo 仓库拥有者）、bob / bob12345（开发者）
- 演示数据：仓库 `alice/demo`（repoId=1），含已合并 PR#1（带行级评论）、冲突 PR#3（feature/conflict2 → master，合并被 409 拒绝）；另有用户练手仓库 `alice/test1`（用户亲手 clone/push 验证过 Smart HTTP，bob 已加为开发者）

## 四、已完成功能（全部实测通过）

任务书要求的功能已全部实现并验证：

| 模块 | 关键实现 |
|---|---|
| 用户认证 | 注册/登录/JWT，BCrypt 密码，AuthInterceptor 统一鉴权，@Anonymous 标注匿名接口 |
| 仓库管理 | JGit 初始化裸仓库 + README 初始提交（内存 DirCache），元数据存 MySQL，逻辑删除 |
| **Git Smart HTTP** | GitHttpConfig：JGit GitServlet 挂 /git/*，Basic 认证复用平台账号；读需 GUEST+，推送需 DEVELOPER+；真实 git clone/push 已验证 |
| 代码浏览 | GitBrowseService：tree/blob/commits(分页)/branches/tags CRUD，二进制检测，默认分支保护 |
| **Diff** | GitDiffService：DiffFormatter 输出解析为结构化 hunks/lines；分支对比用 merge-base 三点比较；前端 DiffViewer 逐行渲染+行号+行级评论锚定 |
| **PR 评审** | PrService 状态机 OPEN→REVIEWING→MERGED/REJECTED/CLOSED（可 reopen）；总体+行级评论；审核 APPROVED/REJECTED；pr_event 全程留痕；已合并 PR 的 diff 展示合并提交变更 |
| **合并** | in-core ResolveMerger 三方合并（裸仓库无工作区），冲突预检接口 merge-preview，RefUpdate 期望旧值防并发；冲突返回 409+冲突文件列表 |
| RBAC | 四角色 OWNER/ADMIN/DEVELOPER/GUEST，公开/私有仓库，PermissionService + @RequireRepoRole AOP 切面；私有仓库对无权者返回 404 隐藏存在性 |
| Issue | 创建/指派/开关/评论，指派需仓库成员 |
| 操作日志 | @OpLog 注解 + OpLogAspect 切面自动记录 |
| 统计看板 | 近30天提交趋势折线图 + PR 状态饼图（ECharts 已暗色适配） |
| 站内通知 | PR/Issue 事件通知 + 未读角标（30s 轮询），列表+已读 |
| 新手指引（2026-12-24 新增） | `/guide` 页（Guide.vue，匿名可访问）：10 步交互式 SVG 提交图动画（建仓→分支→PR→评审→合并）、冲突可视化+四步解决、8 步可复制命令操作指引、可点击 PR 状态机图（与 PrService 真实流转一致）、12 术语大白话速查、四角色权限卡。入口：顶栏常驻链接、工作台可关闭横幅（localStorage: codehub_guide_dismissed）、PrCreate/CodeView 上下文帮助链接 |

**前端页面**：登录/注册、工作台（统计卡+仓库卡片网格）、建仓、仓库布局（9 个图标标签页）、代码浏览（高亮）、提交历史/详情、分支标签、PR 列表/发起/详情（讨论+Diff+时间线）、Issue 列表/详情、成员、统计、日志、设置、通知、新手指引。

## 五、已踩过的坑（重要）

1. **JGit 版本**：6.x 的 http.server 用 javax.servlet，与 Spring Boot 3 不兼容 → 必须用 **JGit 7.x**（jakarta）
2. **JGit 7 API 变化**：`ResolveMerger.getUnmergedPaths()` 返回 `List<String>`（不是 Map）；`FileRepositoryBuilder` 在 `org.eclipse.jgit.storage.file` 包；`RawText` 在 `org.eclipse.jgit.diff` 包
3. **Lombok 与 JDK**：IDEA 曾默认选 OpenJDK 25 导致 `TypeTag :: UNKNOWN` 编译错误 → 已把 `.idea/misc.xml` 改为 JDK 17，pom 中 `lombok.version` 覆盖为 **1.18.40**
4. **前端变量命名**：局部变量不能叫 `ref`（与 Vue 的 ref 函数冲突），已用 `curRef`
5. **Git Bash 中文 curl**：Windows 终端按 GBK 发送中文导致 JSON 解析失败 → 用 UTF-8 文件 `--data-binary @file.json`
6. **已合并 PR 的 diff**：分支合入后直接对比为空 → 改为 diffCommit(mergeSha)
7. **robocopy 在 Git Bash**：需加 `MSYS_NO_PATHCONV=1` 防止路径转义
8. **带斜杠分支名删除 400**（2026-12-24 已修复）：`feature/xxx` 经 encodeURIComponent 变成 `%2F` 拼进 URL 路径，Tomcat 默认拒绝路径中的编码斜杠 → 删除分支/标签接口改为查询参数 `DELETE /code/branches?name=...`（CodeController），前端用 `api.delete(url, { params: { name } })`（BranchesView）。**新增接口时凡是分支名/标签名一律走查询参数或请求体，勿放 URL 路径**
9. **PowerShell `echo >` 写文件是 UTF-16**：含空字节被 git 当二进制（commit 显示 0 insertions，平台显示"二进制文件"）→ 用 `"内容" | Out-File -Encoding utf8 文件名`

## 六、前端设计风格

- 参考 **landing.love** 网站 SaaS 分类的 **Datacurve** 案例（Linear/Vercel 系开发者工具美学）
- **暗色主题**：底 `#0b0e14`、卡片 `#131722`、边框 `#1f2633`、文字 `#e6edf3`；靛蓝→青渐变点缀（`#6366f1 → #22d3ee`）
- Element Plus 官方 dark css-vars + `html.dark`；Diff 用 GitHub Dark 配色；代码高亮 github-dark；ECharts 暗色适配
- 设计变量集中在 `frontend/src/style.css`；头像组件 `components/Avatar.vue`（用户名哈希着色）

## 七、关键文件索引

- 建表脚本：`backend/src/main/resources/schema.sql`
- 配置：`backend/src/main/resources/application.yml`（数据库密码、repo-root、JWT 密钥）
- Git 推拉通道：`backend/.../git/GitHttpConfig.java`
- Diff 与合并核心：`backend/.../service/GitDiffService.java`
- PR 状态机：`backend/.../service/PrService.java`
- 权限核心：`backend/.../security/PermissionService.java`、`RepoRoleAspect.java`
- 前端 Diff 渲染：`frontend/src/components/DiffViewer.vue`
- 前端 PR 详情：`frontend/src/views/repo/PrDetail.vue`
- 新手指引页：`frontend/src/views/Guide.vue`（SVG 动画/状态机/术语表都在此单文件内）

## 八、待办 / 下一步

1. **AI 辅助评审**（用户已确认后期加，当前未做）：
   - 定位"AI 初审意见"，PR 页面按钮触发，意见以特殊身份展示在评论区，**不进入状态机**（最终审核权在人）
   - 注意与"私有化/数据自主可控"卖点的冲突 → 支持 **Ollama 本地模型** + 可配置开关（接口抽象层，兼容 OpenAI 格式 API）
   - 写进开题报告作为扩展功能，让老师认可
2. **开题报告**（2027-01-22 前）：明确"核心完整实现 + 辅助简化实现 + AI 扩展"边界
3. **论文素材**：双存储架构图、PR 状态机图、in-core 合并时序图、Smart HTTP 认证流程；答辩核心问答"Git 自带合并，项目做了什么"→ 托管协议接入/权限隔离/评审流程建模/差异可视化是项目工作，合并算法复用 JGit
4. **答辩演示线**：建仓 → git push → 发 PR → 行级评论 → 审核 → 合并（冲突 PR 演示拒绝）
5. 可选项（未做，勿擅自加）：WebSocket 实时通知、fork、代码搜索、SSH 协议
6. 用户可能需要：运行视频录制、需求分析/系统设计/测试报告文档

## 九、用户偏好

- 中文交流；用户是本科生，Git 基础概念需要通俗解释（2026-12-24 已亲手走完 clone→分支→commit→push 全流程，理解提交/分支/标签/远程概念，可引入 PR 协作等进阶话题）
- 操作风格：用户常说"你来操作吧"，期望直接动手而非只给指引
- 服务管理：用户会要求"运行项目"/"停止"，用后台任务启动前后端，停止后确认端口释放
- 项目只保留 E:\IDEA\codehub 一份