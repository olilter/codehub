# CodeHub 项目指令（AGENTS.md）

> 本文件是项目的持久上下文，AI 助手开始工作前应先阅读。最后更新：2026-12-25。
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
- 演示数据：仓库 `alice/demo`（repoId=1），含已合并 PR#1（带行级评论）、冲突 PR#3（feature/conflict2 → master，合并被 409 拒绝；**feature/conflict2 分支已被用户删除**，PR#3 记录仍在）；标签 `v1.0.0`（指向 master）；用户练手新建的分支 `300`（=master HEAD）、`feature/3`（=feature/hello HEAD）。另有用户练手仓库 `alice/test1`（用户亲手 clone/push 验证过 Smart HTTP，bob 已加为开发者）。用户的 demo 本地克隆在 `E:\IDEA\practice\demo`（练习用，不属于本项目）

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
| **提交图谱/星图视图**（2026-12-25 新增，已合并 main） | 后端 `GET /code/graph?limit=`（GitBrowseService.listGraph：从所有分支头+标签 peel 后的提交 markStart，RevWalk TOPO+COMMIT_TIME_DESC 遍历，返回 commits(含 parentShas)/branches/tags/truncated，limit 20~500）。前端 `components/CommitGraph.vue`：横向泳道布局（最旧在左、最新在右，默认分支预留 0 号泳道），泳道分配算法=按"下一预期 sha"占道、多道汇聚时清空多余道；恒星节点=白热核心+水平衍射芒(spikeH)+湍流置换星云壳(feTurbulence+feDisplacementMap，所有分支 HEAD 和标签都有)；连线=多股光丝束(4 股不同流速/偏移/dash 节奏, pathLength=100 归一化)+柔光晕+SMIL animateMotion 飞驰火星；**亮度层级：默认分支主线 > 特性分支，节点三档（默认HEAD/标签 > 其他HEAD/合并 > 普通）**；Canvas 星空背景+流星；支持鼠标拖动平移(pointer capture，拖动>4px 不触发点击)、悬停恒星在**底部固定信息条**显示提交详情（不遮挡星图）。BranchesView 顶部"列表视图/星图视图"切换（el-radio-button），星图模式下新建分支/标签后 `graphKey++` 重载。提交>60 条边时自动降级为 2 股光丝+关火星。**这是唯一保留的宇宙主题可视化**（用户亲手合并认可）；同日尝试扩展到 PR 星轨/成员星座/统计深空化/首页星座化/通知流星/Diff 光谱，被用户整体否决并回退，见第八节 |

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
10. **SVG 内 group 与外层 HTML 容器同名 class**（2026-12-25）：星云壳 `<g class="cg-shell">` 的旋转动画和容器 `div.cg-shell` 冲突，导致整张卡片 46 秒转一圈 → SVG 内元素 class 必须与外层容器区分（已改 `cg-nebshell`）；scoped 样式对 SVG 和 HTML 元素一视同仁
11. **内置浏览器面板隐藏时**：`tab.screenshot` 报 NATIVE_BROWSER_VIEWPORT_UNAVAILABLE，需用户打开 Browser 面板；且隐藏状态下 `getComputedStyle` 采样 CSS 动画值不会变化（渲染暂停），**不是动画失效**，别误判为 bug 去改代码
12. **后台任务默认 10 分钟超时**：`run_in_background` 启动前后端时不传 timeout 会在 10 分钟后被停掉 → 启动服务时显式传 `timeout: 7200000`
13. **Element Plus 单选按钮原生 input 被样式层盖住**：ax.click 报 "Element is covered"，ax 点 StaticText 报 scrollIntoView 错 → 用 evaluateScript 触发 `label.querySelector('input').click()`
14. **平台新建分支不会让星图长出新枝**：分支只是指向提交的指针，没有新 commit 就没有新节点，只会在对应恒星上多一个徽章——这是 Git 提交图的标准行为，向用户解释即可，不是 bug。用户要看到分叉需在新分支上 commit + push
15. **Vue `v-for="k in N"` 从 1 数到 N**（2026-12-25）：用数字迭代当下标索引数组时 k=N 越界 undefined，整个组件渲染崩溃且只在特定条件暴露 → 遍历数组一律 `v-for="(item, k) in arr"`，别用数字迭代当下标
16. **宇宙主题扩展被整体否决**（2026-12-25）：星图提交树用户认可，但把星座/星空主题扩展到首页、统计、PR、成员、通知、Diff 后被用户严厉否决（"一坨狗屎"），要求全部回退。**常规页面保持 Linear/Vercel 式克制专业风格，不要擅自加主题化装饰**；可视化创新只在用户明确点头的独立视图里做

## 六、前端设计风格

- 参考 **landing.love** 网站 SaaS 分类的 **Datacurve** 案例（Linear/Vercel 系开发者工具美学）
- **暗色主题**：底 `#0b0e14`、卡片 `#131722`、边框 `#1f2633`、文字 `#e6edf3`；靛蓝→青渐变点缀（`#6366f1 → #22d3ee`）
- Element Plus 官方 dark css-vars + `html.dark`；Diff 用 GitHub Dark 配色；代码高亮 github-dark；ECharts 暗色适配
- 设计变量集中在 `frontend/src/style.css`；头像组件 `components/Avatar.vue`（用户名哈希着色）
- **星图视图专属风格**（CommitGraph.vue 内 scoped）：深空底 `#05070f`+星云径向渐变+Canvas 星空/流星；连线配色第一泳道电光蓝 `#38bdf8`、第二泳道熔岩橙 `#fb923c`（参考用户提供的"能量涌动"蓝橙对比图）；恒星节点参考真实恒星照片（白热核+水平衍射芒+纤维星云壳）。**用户对视觉要求高，会直接给参考图，必须对照参考图逐项落实并截图确认**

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
- 提交图谱接口：`backend/.../service/GitBrowseService.java` 的 `listGraph` + `CodeController` 的 `GET /code/graph`
- 星图组件：`frontend/src/components/CommitGraph.vue`（泳道布局/恒星/光丝/拖动/详情条全在此单文件内）；入口切换在 `frontend/src/views/repo/BranchesView.vue`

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
7. **代码状态**（2026-12-25 回退后）：星图功能在本地 main（5b53334，**未 push**，领先 origin/main 1 提交）。同日的"宇宙世界观"扩展可视化（PR 星轨/成员星座/统计深空化/首页星座化/通知流星/Diff 光谱/列表整行可点/统一按钮内微光，含后端 collaboration 与 dashboard 明细接口）**已被用户要求全部回退**，前后端代码已 git restore 到 5b53334 状态，新增组件已删除。当前工作区仅 AGENTS.md 有改动。push 需用户明确要求；用户正在学 Git 终端操作，commit/merge 类操作优先给命令清单让用户自己执行
8. **论文素材可加**：提交图谱的泳道分配算法 + RevWalk 多起点拓扑遍历，是"Git 语义 Web 化"的又一例证，可写进系统设计章节
9. **用户反馈的交互直觉问题（回退时一并撤销，但问题本身仍值得记住）**：统计卡"看着能点但点不进去"、PR/Issue 列表只有标题能点。将来若重做，先问用户要不要，且保持朴素外观

## 九、用户偏好

- 中文交流；用户是本科生，Git 基础概念需要通俗解释（2026-12-24 已亲手走完 clone→分支→commit→push 全流程；2026-12-25 已理解"分支是指针""commit 与 push 的区别""工作区/本地仓库/远程仓库"三区域模型，正在系统学习 Git 终端命令）
- **Git 终端操作用户要自己动手学**：涉及 clone/commit/push 等操作时给可复制的命令清单和逐步说明，让用户自己在终端执行，不要替用户操作；Git 概念问题用类比+表格解释
- 操作风格：平台代码改动用户常说"你来操作吧"，期望直接动手而非只给指引
- 服务管理：用户会要求"全部启动"/"全部停止"，用后台任务启动前后端（显式传长 timeout），停止后确认端口释放
- **视觉偏好（2026-12-25 明确）**：常规页面要朴实、克制、专业（GitHub/Linear 系），命名直白不抽象，图表不浮夸；宇宙星空主题只保留在用户认可的星图提交树里，**不要扩展到其他页面**；看着能点的元素必须真的能点
- 项目只保留 E:\IDEA\codehub 一份