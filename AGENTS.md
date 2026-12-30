# CodeHub 项目指令（AGENTS.md）

> 本文件是项目的持久上下文，AI 助手开始工作前应先阅读。最后更新：2026-12-30。
> 与用户交流使用中文。修改代码前先核对第五节"已踩过的坑"，避免重复犯错。

## 一、项目背景

- **毕设题目**：基于 Spring Boot 与 JGit 的轻量级代码托管与代码评审平台设计与实现
- **任务书原件**：`C:\Users\25234\Desktop\任务书-代码托管与代码评审平台.docx`（已提交，不可改范围）
- **定位**：私有化部署的"小 GitHub"，**面向高校课程设计小组（3~5 人，都是 Git 新手，有老师角色需要看过程）**。核心卖点：JGit 集成、Git 语义 Web 化、Diff 可视化、PR 评审状态机、仓库级 RBAC（任务书明确"重点不在普通 CRUD"）。个人开发者不需要评审（用户实测确认），别试图服务个人
- **人设区别（2026-12-26 讨论结论）**：GitHub/Gitea 是**工具**（假定你会 Git），CodeHub 是**教练**（教你 Git、陪你走完第一次评审）。新手指引/冲突可视化/提交图谱/网页上传都服务这个人设——功能可抄，人设抄不走
- **数据主权的准确说法（勿说错）**：❌ 不能说"代码不出域"——Git 分布式，任何 clone 者本地都有完整副本，任何平台都改不了。✅ 应说"**仓库托管、评审记录、权限与审计日志这些平台独有数据不经过第三方**"；AI 初审走本地 Ollama 时"代码片段不发送给第三方模型服务商"是可验证事实。私有化其他实在价值：内网可用、审计可控、无封禁涨价风险、零成本无限私有仓库
- **不要自称"云端 Git 可视化平台"**：云端≠私有化（自相矛盾）；"Git 可视化"业界专指 GitKraken/Sourcetree 类桌面客户端，会被降级比较
- **关键时间节点**：开题报告 2027-01-22 前；中期检查 2027-02-26 前（核心功能必须可演示）；论文初稿 2027-04-30；答辩 2027-05-14~27

## 二、项目位置与环境

- **项目唯一副本**：`E:\IDEA\codehub`（Documents 下的旧副本已删除，勿再引用旧路径）
- **技术栈**：Spring Boot 3.2.12 + JGit 7.1 + MyBatis-Plus 3.5.6 + MySQL 5.7 + JWT(jjwt) + Vue 3 + Vite 6 + Element Plus + Pinia + ECharts + highlight.js
- **环境**：
  - JDK 17：`C:\Program Files\Java\jdk-17`（IDEA 中 SDK 名为 "17"）
  - Maven 3.9.9：`E:\IDEA\codehub\tools\apache-maven-3.9.9`（阿里云镜像配置 `tools\settings.xml`）
  - MySQL 5.7：本机服务 MySQL57 自启，localhost:3306，root，**口令已移出仓库**（2026-12-29 起在 `backend/config/secrets-local.yml`，不入库），数据库名 **codehub**（12 张表，含 agent_task）
  - Node 24 + npm（前端依赖用 npmmirror 镜像安装）
  - IDEA 2025.2.3：`E:\IntelliJ IDEA 2025.2.3`（机器上另有 OpenJDK 25，**本项目必须用 JDK 17**）
- **目录**：`backend/`（Spring Boot）、`frontend/`（Vue）、`data/repos/`（Git 裸仓库存储）、`tools/`（Maven+镜像配置）
- **GitHub 远程仓库**：https://github.com/olilter/codehub.git（main 分支，已关联 origin）。本仓库 git 身份：olilter / olilter@users.noreply.github.com（全局也已配置）。`.gitignore` 排除 node_modules/target/dist/.idea/data/repos/Maven 安装包。改完代码 commit + push 即可同步；普通 push 只追加不覆盖历史

## 三、启动方式

```bash
# 后端（端口 8080）——本机 tools 目录用绝对 mvn，或仓库自带 wrapper（首次自动下载）
cd E:\IDEA\codehub\backend
..\tools\apache-maven-3.9.9\bin\mvn -s ..\tools\settings.xml spring-boot:run
# 或： ./mvnw -s ../tools/settings.xml spring-boot:run   （Linux/macOS/Git Bash）
# 单元测试： mvn -s ../tools/settings.xml test  / ./mvnw test
# 前端（端口 5173，代理 /api 和 /git 到 8080）
cd E:\IDEA\codehub\frontend
npm run dev   # 静态检查：npm run lint
```

- IDEA 启动：打开 `E:\IDEA\codehub\backend`，SDK 选 17，运行 `CodeHubApplication`；working directory 保持 backend 默认值（仓库路径是相对路径 `../data/repos`）
- 访问 http://localhost:5173
- **测试账号**：alice / alice123（demo 仓库拥有者）、bob / bob12345（开发者）
- 演示数据：仓库 `alice/demo`（repoId=1），含已合并 PR#1（带行级评论）、冲突 PR#3（feature/conflict2 → master，合并被 409 拒绝；**feature/conflict2 分支已被用户删除**，PR#3 记录仍在）；标签 `v1.0.0`（指向 master）；用户练手新建的分支 `300`（=master HEAD）、`feature/3`（=feature/hello HEAD）。另有用户练手仓库 `alice/test1`（用户亲手 clone/push 验证过 Smart HTTP，bob 已加为开发者）。用户的 demo 本地克隆 `E:\IDEA\practice\demo` **已不存在**（2026-12-26 核实目录已删）。另有用户练手仓库 `alice/A`（repoId=2）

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

| **网页文件提交**（2026-12-26 新增，已提交 v1.2.0） | 解决用户实测痛点"上传文件要 clone→add→commit→push 太麻烦"。后端 `GitFileService.commit`：`DirCache.read(reader, 父tree)` 载入内存索引 → `DirCacheEditor.PathEdit/DeletePath` 改路径 → `writeTree` → `CommitBuilder`(parent=分支头) → `RefUpdate.setExpectedOldObjectId` 防并发；空仓库允许在默认分支产生首次提交；单文件≤10MB、单次≤50 文件；路径穿越/文件与目录同名/内容无变化/非分支引用全部拦截。接口 `POST /code/commit`（multipart：branch/message/dir/files[]/deletes[]，DEVELOPER+，`@OpLog("WEB_COMMIT")`）。前端 CodeView：上传按钮+拖拽、新建文件、编辑、删除，均带提交说明；标签/历史版本自动禁用并提示只读；提交后卡片内一行可复制提示"已提交 xxx · 若已 clone 到本地，执行 git pull"（切目录/分支时消失）。**实测 16 项接口用例 + 4 项真实 UI 流程全通过；真实 git clone 取回文件与完整提交链、git fsck 无损坏** |
| **星图工作台**（2026-12-26 新增，已提交 v1.2.0，三期一次做完） | 仓库新增"星图"标签页（`/repo/:id/graph`，GraphWorkbench.vue，Orbit 图标）+ 全屏按钮（**Teleport 到 body** 的 fixed overlay，z-index 1500：高于 topbar 100、低于 EP 弹层 2000+，Esc 退出；勿改回 .page 内 fixed，会被祖先 stacking context 影响）。全屏=整屏深空场景：共用 starSky 星空画布铺满（opts.drift+lively：星场 3.2px/s 视差漂移、深闪烁、流星 2~5s 一颗）+ 双层星云反向错速漂移（gw-nebula 46s / gw-nebula-b 61s），星图画布区 flex 撑满剩余高度并 margin:auto 居中，面板玻璃质感通顶；非全屏模式一切照旧（starSky 默认参数=原卡片观感，勿改默认值）。CommitGraph 增加交互模式 props（interactive/selectedShas/prLinks）+ emit select：单击恒星/标签/图例=选中（青色选中环+序号徽章，最多 2 颗，再点取消），非交互模式行为不变（分支页星图零回归）。右侧克制暗色面板三态：0 选=说明+活跃 PR 列表；1 选=提交详情+变更文件（点文件跳 code?ref=sha&file=路径）+父提交链接+浏览此版本/查看 Diff/建分支/建标签/发起 PR（仅分支头）；2 选=双星直接对比（`GET /code/diff?direct=true` 跳过 merge-base 两点比较，后端 GitDiffService.diffBranches 重载）+双向 PR 预填跳转。PR 评审连线=源分支头→目标分支头向上拱起虚线弧（OPEN 靛蓝/REVIEWING 琥珀，流动 dash+箭头），中点 HTML 徽章"PR #n"点击进 PR 详情；分支已删的 PR 不画线。**合并只走 PR 流程，星图不做直合**。配套：PrCreate 读 query.source/target 预填；CodeView 读 query.ref/path/file（此前 ?ref= 一直被忽略的缺口已补）。**实测全流程通过**：选中/详情/建分支/建标签/网页提交制造分叉/发 PR/PR 连线/双星对比/全屏/分支页回归 |
| **图标系统与视觉质感**（2026-12-26，已提交 e2c0fa7 并 push） | Element Plus 旧图标（1024 网格实心）→ **Lucide**（24 网格线性），`unplugin-icons` + `@iconify-json/lucide` 构建期编译为 Vue 组件（零运行时、完全离线）。语义映射：Logo/登录=GitBranch、我的仓库=FolderGit2、进行中PR=GitPullRequest、我发起的PR=GitPullRequestCreate、指派任务=ListTodo、指引横幅=Sparkles、仓库 tabs=Folder/History/GitBranch/GitPullRequest/CircleDot/Users/ChartLine/ScrollText/Settings。`@element-plus/icons-vue` 直接依赖已卸载（element-plus 自身仍传递依赖，安全）。Logo 三层渐变+内高光/内阴影玻璃倒角+外微光环+靛蓝辉光；全局 `.card`/`.repo-card` 顶部微光 sheen+纵向渐变+内描边高光+双层投影，悬停上浮 2px+边框光环；按钮配色对齐主流：主按钮 `#5e6ad2`(Linear 靛蓝)、次要 `#1a2030`/边框 `#2c3547`(GitHub Dark)、成功 `#238636`→`#2ea043`、危险 `#da3633`→`#e5484d`。同批做了统计去卡片化+对齐（`.stat-strip`，避免与可点击卡片混淆） |
| **前端设计两轮打磨**（2026-12-26，已提交 v1.2.0） | **第一轮**：favicon.svg；通知项常驻透明左边框防跳动；登录 ✓ 换 Lucide Check；`:focus-visible` 键盘可达；Firefox `scrollbar-color`；表格/mono `tabular-nums`；PR/Issue/提交列表**整行可点**（`.row-link` + `@row-click`，外观不变）；相对时间 `timeAgo` + title 完整时间（新增 `utils/format.js`，兼容 ISO 字符串与毫秒时间戳）；工作台搜索即时本地过滤；**JetBrains Mono woff2 自托管** `public/fonts/`（400/700，完全离线）用于代码/Diff/SHA。**第二轮**：详情页/评论/日志/成员时间统一 timeAgo；PR 评论/审核、Issue 评论、Diff 行级评论、成员表补 Avatar 小头像；Settings 危险区 `#cf222e`→`#f85149` + 红描边容器；标签名 mono；Stats resize 监听与 ECharts 实例随卸载清理；**Diff 行号仅真正可评论的行才显示手型 + hover 靛蓝 "+"**（修复"假可点"，`.ln-click` 类）；PrCreate 同分支提示+禁用发起按钮、无差异提示；PrDetail mergeSha 变链接+复制按钮；日志 21 种操作码中文化（title 保留原码）。全部构建+浏览器实测通过，星图/Guide 零改动 |

**前端页面**：登录/注册、工作台（统计卡+仓库卡片网格）、建仓、仓库布局（9 个图标标签页）、代码浏览（高亮）、提交历史/详情、分支标签、PR 列表/发起/详情（讨论+Diff+时间线）、Issue 列表/详情、成员、统计、日志、设置、通知、新手指引。

| **健壮性修复批次**（2026-12-29，16 项审计问题全部修复，35 项接口/Git 实测 + 浏览器 UI 冒烟全过，已提交 ced2c18 并 push，标签 v2.1.0） | ① Issue 取消指派/重开 null 写入（lambdaUpdate 显式 set）② 通知 content 统一截断 500（评论 TEXT 不再拖垮整笔事务）③ **合并两阶段**：GitDiffService.planMerge（建提交对象不动引用）→ DB 写 MERGED → applyMerge（推进引用），失败事务回滚无脏状态；merge 前 isMergedInto 幂等检查，残留状态补记不造重复合并提交；合并通知 try/catch 不拖累主流程 ④ 统计总提交数/贡献者改全分支+标签完整遍历（TOPO+时间序），趋势仍 30 天窗口 ⑤ 公开仓库匿名浏览：RepoController detail/members 加 @Anonymous（Code/Stats/PR/Issue 读接口原本已有）⑥ Git 通道匿名可 clone 公开仓库（filter 放行→resolver 按 visibility 授 GUEST），推送仍须 DEVELOPER ⑦ **ReceivePack PreReceiveHook 保护默认分支**：禁删除、禁非快进强推（与网页端对等）⑧ 仓库删除=deleted 写自身 id（避同名唯一键冲突，repo.deleted 已改 BIGINT）+ 磁盘目录归档改名 `.deleted-{id}`，同名可重建 ⑨ PR/Issue 取号：RepoMapper.lockForNumber 行锁串行 + **事务 READ_COMMITTED**（RR 快照读会让行锁失效）+ DuplicateKey 重试兜底 ⑩ 行评版本锚定：pr_comment 加 side 列（OLD/NEW），DiffResult 加 headSha；DiffViewer 只渲染 commitSha=当前 diff 头的评论，删除行按 OLD+旧行号渲染；过期行评转讨论区带"历史版本"标签；PrDetail 各请求独立容错 ⑪ 关闭/重开按钮仅作者或 ADMIN+ 可见；删除仓库危险区仅 OWNER 可见 ⑫ 源分支被删的 PR：diff 回退发起时 sourceSha，页面不再一断全断 ⑬ >2MB 预览显式 getSize 检查返 400 友好提示；RepoLayout 加载失败显示错误卡片不再死转圈 ⑭ OpLogAspect 从 prId/issueId 反查 repoId，PR/Issue 操作入仓库日志；deleteComment 补 @OpLog ⑮ 教练真实停止：/api/coach/stop + 代际令牌（stop 立即释放会话，旧线程不影响新提问）；AI 初审 insert/submit 失败释放 running 标记（不再永久 409）⑯ **AuthInterceptor 身份泄漏修复**：实现 AsyncHandlerInterceptor，SSE 异步启动即清 UserContext + preHandle 开头兜底清（否则线程复用把上个用户身份带给匿名请求）。**数据库迁移已对运行库执行**：pr_comment.side、repo.deleted BIGINT |
| **安全批+工程快赢**（2026-12-29，44 项实测全过含 35 项回归，已提交 ced2c18 并 push，标签 v2.1.0） | JWT 密钥/DB 口令移出仓库（secrets-local.yml，模板入库），JWT 72h→24h，密钥缺失启动即失败；stats 不再返回 recentLogs（匿名可见日志漏洞）；userInfo 剥离 email（/me 保留）；CORS 收紧 localhost:5173；登录/注册单 IP 限流 20 次/分（RateLimitFilter）；密码下限 8 位；注册错误不明示用户名存在；500 不回传内部消息；日志 debug→info；OpLog 参数脱敏截断；Git 通道统一"不存在或无权"防探测；建仓响应去 diskPath；安全响应头（后端 Filter+Vite dev headers 含 CSP，浏览器实测星图/统计/工作台零报错）；**设置页改默认分支同步裸仓库 HEAD+校验分支存在**；AI 初审 GET→POST；**Boot 3.2.5→3.2.12**（3.2 线最终补丁，全量回归无异常）；前后端版本统一 2.1.0；新增 README/CHANGELOG/LICENSE(MIT)/配置模板；AGENTS.md 校正（AI 已完成/12 表）。**用户待办：阿里控制台轮换旧 AI key** |
| **87 项审计批次修复**（2026-12-29，v2.2.0） | 高危：① 建仓改"先写库再建盘"（DB 插入失败不留孤儿目录，Git 初始化失败清目录并回滚）② 删仓库的磁盘归档改名移到**事务提交后**（回滚时路径不变）③ 改默认分支改"先更新库再同步 HEAD"（同步失败回滚）④ Git Basic 认证加**单 IP 失败限流**（5 分钟 20 次）且**错凭证直接 401 不再降级匿名**⑤ JGit 7.1.0→**7.1.1**（修 CVE-2025-4949）⑥ 全局异常补坏 JSON/缺参/类型不符/超长/方法不支持→400/405/413，不再落 500。中危：⑦ requests DTO 全面加 @Size（对齐列宽，超长 400 非 500）⑧ 注册先查后插改唯一键兜底（并发同名不 500）；登录用户不存在也跑一次 BCrypt 抹平时序⑨ 读接口权限探测统一（PR/Issue 无权限与不存在都返同一条 404，防编号枚举）⑩ PR merge 加 `FOR UPDATE` 行锁 + reopen 后重新加锁查重；同分支对查重移到锁后⑪ 通知写入统一 try/catch（通知失败不回滚评论/指派）⑫ 用户已注销时 userInfo 载荷空安全（新增 userInfoById 占位）；AuthInterceptor 每次校验用户存在（注销即失效）⑬ 统计不再吞 Git 异常（目录缺失报错非假装 0）、贡献者按邮箱去重、工作台排除已删仓库⑭ ToolRegistry AI diff 源分支删除回退 sourceSha；提交列表 off-by-one 修（多返回1条）⑮ normalizePath 改分段校验（拒绝空段/./.. 但放行 foo..bar）；disk_path 经 resolveRepoDir 校验不逃逸 repoRoot⑯ applyMerge 不再把 FORCED 当成功；网页提交上限对齐 multipart（5 文件×10MB≤55MB，max-request-size 50→55MB）⑰ OpLog CREATE_REPO 从返回值回填 repoId⑱ MCP 错误/GET/DELETE 补认证与不回传内部异常⑨ 教练/AI 评审加单用户限流 + 教练会话空闲定时清理⑳ 演示密钥模板去掉可用占位默认值。工程：Maven Wrapper（mvnw，aliyun 源）、AgentBootstrap 启动自动迁移旧库列（pr_comment.side/repo.deleted BIGINT）、存量库升级 SQL、GitHub Actions CI、后端首个单测（JwtUtil/路径校验/normalize 9 例全过）、前端 ESLint、CHANGELOG 补 v1.1.0 节、README 改 mvnw+127.0.0.1+MCP+seed-demo.sh 说明。**未做（需用户决策）**：Spring Boot 升 3.3/3.4（现锁 3.2.12 线）、HTTPS/反向代理、localStorage→httpOnly Cookie、仓库重命名 API、级联删除成员/PR（当前按数据主权归档保留）、完整 E2E 测试套件 |

| **视觉重构 + 提交图谱画布**（2026-12-30，v2.3.0） | 配色从靛蓝/亮青整体迁移为「中性石墨黑 + 单一孔雀青/松石绿」：`style.css` 令牌全量替换（`--primary #2bb8a8`、`--primary-action #0c7c70`、`--bg #0a0b0d`、`--card #16171b`、`--border #24252b`、`--text #f2f3f5` 等），新增 `--*-rgb` 与 `--code-fg/--danger-soft/--diff-add-rgb` 令牌；卡片去掉径向渐变改纯面，按钮去掉外发光。工作台改编辑式双栏（报头 + `.repo-panel/.repo-row` 仓库索引 + 右侧 288px 概览/新手路径）；仓库标识改主题色 FolderGit2 徽记。**星图更名「提交图谱」**，分支页的图谱切换已移除，页签挪到「提交」旁；`CommitGraph.vue` 去掉星空/星云/流星/流光/恒星，**`starSky.js` 已删除**，改为静态线框 + 低饱和泳道 + 点阵画布，节点可自由拖动、连线实时重算贝塞尔、画布范围跟随可视区域、支持重置布局；全屏工作台改纯 `var(--bg)`。Guide/Coach/StatsView 等旧色硬编码全部令牌化；CodeView 改用 `highlight.js/lib/core` 按需注册 20 种语言，StatsView 改用 `echarts/core` 按需注册；CodeView 等多页补齐 `onMounted` 异步失败处理；提交图谱时间复用 `utils/format.js`。DESIGN.md 与 CHANGELOG 已同步。**旧的宇宙/星图视觉描述作废，以本条和第六节为准** |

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
14. **平台新建分支不会让提交图谱长出新枝**：分支只是指向提交的指针，没有新 commit 就没有新节点，只会在对应节点上多一个徽章——这是 Git 提交图的标准行为，向用户解释即可，不是 bug。用户要看到分叉需在新分支上 commit + push
15. **Vue `v-for="k in N"` 从 1 数到 N**（2026-12-25）：用数字迭代当下标索引数组时 k=N 越界 undefined，整个组件渲染崩溃且只在特定条件暴露 → 遍历数组一律 `v-for="(item, k) in arr"`，别用数字迭代当下标
16. **宇宙主题扩展被整体否决并已移除**（2026-12-25 否决扩展，2026-12-30 提交图谱也去星空化）：常规页面与提交图谱统一保持 Linear/Vercel 式克制专业风格，**不要加星空/星云/流星/流光/霓虹发光装饰**；可视化创新只在用户明确点头的独立视图里做
17. **PowerShell 5 按 GBK 读无 BOM 的 UTF-8 `.ps1`**（2026-12-26 真踩到）：脚本里的中文字面量直接乱码（"网页上传测试"→"缃戦〉涓婁紶娴嬭瘯"），还会吃掉行尾反引号导致续行断裂、报 `-F 不是 cmdlet` → **写完 .ps1 必须转成带 BOM 的 UTF-8**：`[IO.File]::WriteAllText($p, [IO.File]::ReadAllText($p,(New-Object Text.UTF8Encoding $false)), (New-Object Text.UTF8Encoding $true))`。这是第 9 条的延伸
18. **lucide 内层 `<g>` 自带 stroke-width=2 会覆盖 iconCustomizer**（2026-12-26）：vite.config.js 里设的 1.75 不生效，需全局 CSS 把 svg 内元素压到 1.75（Logo 单独 2.2）
19. **后端无 devtools，改 Java 必须重启**：pom 无 spring-boot-devtools，`mvn compile` 不会让运行中服务生效 → 停掉 8080 进程再后台重启（显式长 timeout）。另注意：`Result` 成功码是 **0** 不是 200；`/code/commits` 直返 `List<CommitInfo>` 不是分页对象——写测试断言别搞错
20. **Read 工具可能返回过期文件快照**（2026-12-26 遇到）：读到的内容与磁盘不一致（曾读到已不存在的 PageResult 引用）→ 关键文件改动后用 Shell 读磁盘复核，别据过期内容下判断
21. **删仓库/删目录属不可逆操作，会被安全策略拦截**（2026-12-26）：即使是自己建的测试仓库，"清理"理由也不构成授权 → 必须先让用户明确同意，**勿绕过或换手段达成同样结果**
22. **pointerdown 立即 setPointerCapture 会吞掉子元素 click**（2026-12-26 提交图谱工作台真踩到）：捕获后 mouseup/click 重定向到捕获容器，节点/标签的 @click 永不触发（容器外的图例却正常，极具迷惑性）→ **超过拖动阈值（4px）再捕获**，pointerup 用 hasPointerCapture 守卫释放；提交图谱节点拖动也沿用此约定
23. **watch(ref(数组)) 默认浅监听**（2026-12-26）：push/splice 原地改数组不触发回调，详情永不加载且无报错 → 监听选中数组这类原地 mutate 的 ref 必须 `{ deep: true }`
24. **内置浏览器 a11y 快照偶发漏掉 el-dialog footer/输入框**（2026-12-26）：DOM 里可见但快照无 ref，且同名 textbox 带 label 名（如 textbox "标题"）而非 placeholder → 匹配 ref 时别只按 placeholder 正则；拿不到 ref 可用键盘焦点链（Tab 到按钮+Enter）兜底
25. **git push 报 `RPC failed; HTTP 502` + `send-pack: unexpected disconnect`**（2026-12-26 真踩到）：读操作（ls-remote/fetch）正常、只有 push 挂，增大 http.postBuffer、强制 HTTP/1.1 均无效 → **`git push --no-thin origin main` 一次成功**（thin pack 协商被网关掐断）。遇到同样报错先试 --no-thin，别反复裸重试
26. **MyBatis-Plus `updateById` 默认忽略 null 字段**（2026-12-29 真踩到）：Issue 取消指派（assigneeId=null）、重开任务（closedAt=null）接口返回成功但数据库没变，刷新后原值还在 → 凡是需要把字段**写成 null** 的更新，一律用 `Wrappers.lambdaUpdate().eq(id).set(字段, null)` 显式 set，别用 `updateById(实体)`。已修 IssueService.assign/changeStatus；其余 updateById 调用排查过无此风险
27. **MySQL RR 隔离级别下行锁串行化失效**（2026-12-29）：`SELECT ... FOR UPDATE` 是锁定读（读最新已提交），但同事务内普通 SELECT 仍用事务快照 → 拿到锁后取号读到的还是旧 max，重试也读快照，并发创建照样撞唯一键 → 取号事务标 `@Transactional(isolation = READ_COMMITTED)`（IssueService/PrService.create 已改）
28. **JGit `ObjectLoader.getBytes(limit)` 对松散对象不抛 LargeObjectException**（2026-12-29）：3MB 文件照样整块返回，limit 形同虚设 → 大小限制必须自己 `loader.getSize() > 阈值` 先检查（GitBrowseService.getBlob 已改）
29. **SSE 异步请求不走 afterCompletion，ThreadLocal 身份泄漏**（2026-12-29 浏览器实测抓到）：异步启动时 Spring 调 `afterConcurrentHandlingStarted` 而非 afterCompletion，Tomcat 线程带着 UserContext 被复用 → 匿名请求读到上个用户身份（公开仓库显示"拥有者"+管理标签页，安全漏洞）→ AuthInterceptor 改实现 **AsyncHandlerInterceptor**（注意不是 HandlerInterceptor，后者没有该方法），异步启动即清 + preHandle 开头兜底清
30. **JGit 7 推送拒绝 API**（2026-12-29）：`ReceivePack.sendError` 只收 String；`ReceiveCommand.reject(IOException)` 是包私有 → 逐条拒绝用 `cmd.setResult(ReceiveCommand.Result.REJECTED_OTHER_REASON, "原因")`
31. **Windows 凭据管理器污染"匿名"git 测试**（2026-12-29）：用户练手 push 过 localhost:8080，凭据已缓存 → 不带账号的 clone/push 实际自动带凭据，匿名测试假通过/假失败 → 匿名 git 命令一律加 `-c credential.helper=` 禁用助手

32. **JGit `RefUpdate.Result` 没有 `OK` 常量**（2026-12-29 编译报错）：判断 ref 更新成功要用白名单枚举 `NEW/FORCED/FAST_FORWARD/NO_CHANGE`（`link()` 成功返回 `FORCED` 或 `NEW`），别写不存在的 `.OK`；切换默认分支的 HEAD link 同理白名单。另 `applyMerge` 带 expectedOldObjectId 时 `FORCED` 属语义异常，不再当成功放行
33. **改默认分支/建仓/删仓的 Git 写操作顺序**（2026-12-29）：MySQL 事务与 JGit 磁盘操作非原子，务必"**先做可回滚的 DB 写，把不可回滚的磁盘动作（建目录/归档改名/HEAD 推进）放最后或放 `TransactionSynchronization.afterCommit`**"，任一失败都能靠事务回滚保持一致；建目录失败还要手动 `deleteRecursively` 清理半成品

## 六、前端设计风格

- 参考 **Linear / Vercel 系**开发者工具美学：克制、专业、近 Linear；动效收敛（颜色 150ms、位移/缩放 160–180ms、禁止 `transition: all`、`prefers-reduced-motion`、hover 指针门控），常规页面与提交图谱共用同一套设计系统
- **暗色主题（2026-12-30 起）**：中性石墨黑画布 `#0a0b0d`、副底 `#111216`、卡片 `#16171b`、悬停面 `#1c1d22`、边框 `#24252b/#34363f`、主文字 `#f2f3f5`、次要 `#9ca1ac`；单一主题色孔雀青 `--primary #2bb8a8` / `--primary-bright #5eead4`，主按钮 `#0c7c70`（白字对比度 ≈5:1），品牌渐变 `#5eead4 → #21ae9f`；语义色 info `#79c0ff`、warning `#fbbf24`、success `#238636/#3fb950`、danger `#da3633/#f85149`
- 半透明色统一用 `rgba(var(--primary-rgb), α)` 等 RGB 令牌；代码文字 `--code-fg #7ee787`、删除强调 `--danger-soft #ffa198`；Canvas 图表通过 `getComputedStyle` 读取 CSS 变量
- 设计变量集中在 `frontend/src/style.css` + `DESIGN.md`；头像组件 `components/Avatar.vue`（用户名哈希着色）；提交图谱泳道色板内置于 CommitGraph.vue（主线孔雀青 + 低饱和辅助色）
- Element Plus 官方 dark css-vars + `html.dark`；Diff 用 GitHub Dark 语义色；代码高亮 github-dark（`highlight.js/lib/core` 按需 20 种语言）；统计图用 `echarts/core` 按需注册 Line/Pie/Grid/Tooltip/Legend/Canvas
- 工作台（Dashboard）为编辑式双栏布局：报头（日期 eyebrow + 38px 问候 + 主操作）→ 仓库索引列表（`.repo-panel/.repo-row`）→ 右侧 288px sticky 概览 + 新手路径；仓库使用主题色 FolderGit2 徽记
- **提交图谱风格**（CommitGraph.vue）：静态线框图谱（无星空/星云/流星/流光/闪烁动画，`starSky.js` 已删除），`var(--bg-soft)` 画布 + 22px 淡点阵；节点可自由拖动（>4px 阈值才捕获指针），连线实时重算平滑贝塞尔，画布尺寸跟随可视区域（ResizeObserver），节点/标签/徽章边界收拢，图例提供“重置布局”

## 七、关键文件索引

- 建表脚本：`backend/src/main/resources/schema.sql`
- 配置：`backend/src/main/resources/application.yml`（repo-root 等非敏感项）。**敏感信息全部不入库**（2026-12-29 起）：AI key `${CODEHUB_AI_KEY:}`、JWT 密钥 `${CODEHUB_JWT_SECRET:}`（有效期 24h）、数据库口令 `${CODEHUB_DB_PASSWORD:}`，实际值放 `backend/config/ai-local.yml` / `secrets-local.yml`（已 gitignore，模板 `*.yml.example` 入库）或环境变量。**旧 AI key 与旧 JWT 密钥曾泄露进 git 历史：AI key 须在服务商控制台轮换（用户操作，尚未确认完成）；JWT 密钥已换新，旧令牌全部失效**
- Git 推拉通道：`backend/.../git/GitHttpConfig.java`
- Diff 与合并核心：`backend/.../service/GitDiffService.java`
- PR 状态机：`backend/.../service/PrService.java`
- 权限核心：`backend/.../security/PermissionService.java`、`RepoRoleAspect.java`
- 前端 Diff 渲染：`frontend/src/components/DiffViewer.vue`
- 前端 PR 详情：`frontend/src/views/repo/PrDetail.vue`
- 新手指引页：`frontend/src/views/Guide.vue`（SVG 动画/状态机/术语表都在此单文件内）
- 提交图谱接口：`backend/.../service/GitBrowseService.java` 的 `listGraph` + `CodeController` 的 `GET /code/graph`
- 提交图谱组件：`frontend/src/components/CommitGraph.vue`（泳道布局/节点拖动/贝塞尔连线/点阵画布/详情条/交互模式/PR 连线全在此单文件内）；无分支页切换，入口在 RepoLayout 页签「提交图谱」
- 提交图谱工作台：`frontend/src/views/repo/GraphWorkbench.vue`（面板三态/节点操作/双星对比/全屏全在此单文件内）；路由 `/repo/:repoId/graph`，页签顺序为 代码/提交/提交图谱/分支标签/...
- 无 starSky.js（2026-12-30 已删除）；不要把星空/星云/流光/霓虹装饰加回任何页面
- 统一时间格式：`frontend/src/utils/format.js`（fmtTime/timeAgo，兼容 ISO 字符串与毫秒时间戳；列表与评论用 timeAgo+title，时间线用 fmtTime）
- **网页文件提交**：`backend/.../service/GitFileService.java`（in-core 提交核心）+ `CodeController` 的 `POST /code/commit`；前端 `frontend/src/views/repo/CodeView.vue`（上传/拖拽/新建/编辑/删除/同步提示全在此单文件内）
- 图标配置：`frontend/vite.config.js`（unplugin-icons + stroke-width 定制）

## 八、待办 / 下一步

1. **AI 辅助评审**（✅ 已完成，2.0 提交 02c70d6）：AI 初审 Agent（ReAct+SSE 直播，codehub-ai 身份落评论，**不进入状态机**）+ MCP Server（只读工具）+ Git 教练 RAG 对话均已实现。OpenAI 兼容端点抽象（阿里 Token Plan / Ollama 本地均可），provider=mock 可无密钥联调。**遗留边界**：AI 状态单进程内存（单实例部署适用）、教练无额度限制、云端模型会收到 diff/按需文件（本地 Ollama 可解）
2. **开题报告**（2027-01-22 前）：明确"核心完整实现 + 辅助简化实现 + AI 扩展"边界
3. **论文素材**：双存储架构图、PR 状态机图、in-core 合并时序图、Smart HTTP 认证流程；答辩核心问答"Git 自带合并，项目做了什么"→ 托管协议接入/权限隔离/评审流程建模/差异可视化是项目工作，合并算法复用 JGit
4. **答辩演示线**：建仓 → git push → 发 PR → 行级评论 → 审核 → 合并（冲突 PR 演示拒绝）
5. 可选项（未做，勿擅自加）：WebSocket 实时通知、fork、代码搜索、SSH 协议
6. 用户可能需要：运行视频录制、需求分析/系统设计/测试报告文档
7. **代码状态（2026-12-30 更新）**：v2.3.0 已提交并打标签（视觉重构、提交图谱画布、按需引入、token 收敛与前端单测）。历史标签链：v1.0→902847d、v1.1.0→视觉升级、v1.2.0→6bae480、v2.0.0→AI/教练、v2.1.0→ced2c18、v2.2.0→e9e17c0、v2.2.1→c4d76ce。commit/push 仍需用户明确要求。2026-12-25 那批"宇宙世界观"扩展（PR 星轨/成员星座/统计深空化/首页星座化/通知流星/Diff 光谱等）已全部回退，**勿重做**
8. **论文素材可加**：提交图谱的泳道分配算法 + RevWalk 多起点拓扑遍历，是"Git 语义 Web 化"的又一例证，可写进系统设计章节
9. **用户反馈的交互直觉问题**：统计卡"看着能点但点不进去"已于 2026-12-26 通过去卡片化解决；PR/Issue/提交列表已于同日第一轮打磨改为整行可点（外观不变）；Diff 行号"假可点"已于第二轮修复（仅可评论行显示手型）
10. **待用户授权清理**：测试仓库 `alice/ui-upload-scratch`（repoId=5，含网页提交实测数据）仍在仓库列表与磁盘 `data/repos/1/ui-upload-scratch.git`。删仓库不可逆，需用户明确授权（见第五节第 21 条）。用户 demo（id=1）master 已还原到测试前 `0a112e3`，其他分支（300 / feature/3 / feature/conflict / feature/hello）与 v1.0.0 标签均未受影响。**星图工作台实测在 alice/A（id=2）留下 additive 测试数据**：分支 `feature/graph-test`、提交 `1428d31`（graph-test.txt）、标签 `v0.1-test`、PR#1（id=7，星图工作台链路测试，**已关闭**；第二轮实测曾临时 reopen 验证后关回，时间线多两条留痕）——清理需用户授权
11. **三个创新点表述（可直接写进开题报告，2026-12-26 定稿）**：① 面向教学场景的评审流程建模（PR 状态机+行级评论锚定+事件留痕，配合交互式指引与冲突引导，形成"学习—实践—评审"闭环）；② 提交图谱泳道布局算法（多起点拓扑遍历+泳道占用回收，Git DAG 语义 Web 化）；③ 数据主权约束下的 AI 辅助初审（OpenAI 兼容抽象层支持本地 Ollama，AI 意见不参与状态流转，人保留最终审核权）。**注意别硬吹**：状态机/RBAC/事件留痕是工程严谨性不是创新（GitHub 都有）；AI 代码评审本身也不新（Copilot/CodeRabbit 早有），新意在"本地 + 不进状态机 + 教学式输出"三者组合。本科毕设 2~3 个创新点足够，不要求世界首创
12. **下一步优先级（用户已认可）**：网页上传已完成 → **补核心机制理解（答辩真正的分）** → AI 初审往后放。用户自述"项目几乎都由 AI 完成、自己是 Git 小白"，这是真实答辩风险，需能自己讲清 4 个必问点：裸仓库 in-core 合并（无工作区用内存索引）、PR 状态机设计意图与非法流转、Smart HTTP 复用平台账号做权限隔离、行级评论为何存 commit sha+行号。**已讲透的**：commit 本质=造对象+移动分支指针（push 只是搬运，网页上传对象直接诞生在服务端故无需 push）、分叉与 fast-forward 判据（比 sha 祖先可达性，不比日志文本，永远客户端发起）、merge vs rebase、RefUpdate 期望旧值防的是服务端并发而非本地分叉、force push 会抹掉他人提交

## 九、用户偏好

- 中文交流；用户是本科生，Git 基础概念需要通俗解释（2026-12-24 已亲手走完 clone→分支→commit→push 全流程；2026-12-25 已理解"分支是指针""commit 与 push 的区别""工作区/本地仓库/远程仓库"三区域模型，正在系统学习 Git 终端命令）
- **Git 操作默认由 AI 执行（2026-12-26 用户明确纠正，覆盖旧偏好）**：用户原话"你来执行，我说我要自己来你再让我自己来"。即 clone/commit/push/tag 等默认直接动手，**只有用户明说要练手时才给命令清单**。此前"一律给清单让用户自己执行"的写法已作废
- Git 概念问题用类比+表格+图解释。学习进度：2026-12-24 亲手走完 clone→分支→commit→push；2026-12-25 理解"分支是指针""commit 与 push 区别""三区域模型"；2026-12-26 理解 tag 是钉死的指针、网页提交原理、分叉与合并、fast-forward 判据
- 操作风格：平台代码改动用户常说"你来操作吧"，期望直接动手而非只给指引
- 服务管理：用户会要求"全部启动"/"全部停止"，用后台任务启动前后端（显式传长 timeout），停止后确认端口释放
- **视觉偏好（2026-12-25 明确，2026-12-30 更新）**：常规页面要朴实、克制、专业（GitHub/Linear 系），命名直白不抽象，图表不浮夸；**当前配色为中性石墨黑 + 孔雀青/松石绿主题，提交图谱也已去星空化改为画布式线框图谱**；不要恢复星空/星云/流光装饰，不要扩展到其他页面；看着能点的元素必须真的能点
- 项目只保留 E:\IDEA\codehub 一份