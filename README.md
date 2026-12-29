# CodeHub

基于 Spring Boot 与 JGit 的轻量级代码托管与代码评审平台（毕业设计项目）。

面向高校课程设计小组（3~5 人，Git 新手，含教师角色）的私有化"小 GitHub"：JGit 集成、Git 语义 Web 化、Diff 可视化、PR 评审状态机、仓库级 RBAC，并内置 Git 教练（RAG 问答）与 AI 初审 Agent。

## 技术栈

- 后端：Spring Boot 3.2.12 · JGit 7.1 · MyBatis-Plus 3.5.6 · MySQL 5.7 · JWT(jjwt) · BCrypt
- 前端：Vue 3 · Vite 6 · Element Plus · Pinia · ECharts · highlight.js · Lucide 图标
- AI（可选）：OpenAI 兼容端点（阿里 Token Plan / Ollama 本地模型），手写 ReAct 循环 + SSE 直播

## 核心功能

- 用户认证（注册/登录/JWT）、仓库管理（JGit 裸仓库 + MySQL 元数据）
- Git Smart HTTP：真实 `git clone/push`，公开仓库可匿名克隆，默认分支禁删/禁强推
- 代码浏览、提交历史、分支/标签、提交星图可视化、网页文件提交
- Diff 可视化 + 行级评论（版本锚定）、PR 状态机（OPEN→REVIEWING→MERGED/REJECTED/CLOSED）
- in-core 三方合并 + 冲突预检、Issue 任务、仓库级 RBAC（OWNER/ADMIN/DEVELOPER/GUEST）
- 操作日志、统计看板、站内通知、新手指引、Git 教练对话、AI 初审（不参与状态机，终审权在人）

## 快速开始

环境：JDK 17、Node 18+（推荐 20/24）、MySQL 5.7（localhost:3306）。构建使用 Maven Wrapper（首次运行自动下载 Maven 3.9.9，阿里云镜像），无需本机安装 Maven。

```bash
# 1. 初始化数据库（创建 codehub 库与 12 张表）
#    Windows 也可用："C:\Program Files\MySQL\MySQL Server 5.7\bin\mysql.exe" -uroot -p < backend/src/main/resources/schema.sql
mysql -u root -p < backend/src/main/resources/schema.sql
#    已有旧库升级 v2.1.0：mysql -u root -p codehub < backend/src/main/resources/db/migration/v2.1.0-upgrade.sql
#    （后端启动时也会自动执行同样的列级迁移）

# 2. 配置本地私密信息（文件已 gitignore）
cp backend/config/secrets-local.yml.example backend/config/secrets-local.yml
#    填入 JWT 密钥（建议 node -e "console.log(require('crypto').randomBytes(48).toString('hex'))"）与数据库口令
cp backend/config/ai-local.yml.example backend/config/ai-local.yml
#    填入 AI key；无 key 可将 application.yml 的 codehub.ai.provider 改为 mock

# 3. 启动后端（8080）
cd backend
./mvnw -s ../tools/settings.xml spring-boot:run        # Linux/macOS/Git Bash
# Windows PowerShell: .\mvnw.cmd -s ..\tools\settings.xml spring-boot:run

# 4. 启动前端（5173，代理 /api 与 /git 到 8080）
cd frontend
npm install --registry=https://registry.npmmirror.com
npm run dev
```

访问 http://localhost:5173 。文档中的演示账号（`alice / alice123`、`bob / bob12345`）不在仓库内置数据里，新环境可运行 `bash scripts/seed-demo.sh` 一键创建，或自行注册同名账号。

## 目录结构

```
backend/   Spring Boot 后端（controller/service/mapper/security/git/agent/coach）
frontend/  Vue 3 前端（views/components/stores/utils）
data/repos Git 裸仓库存储（运行时生成，不入库）
tools/     Maven settings 镜像配置（Maven 本体由 backend 的 mvnw 自动下载）
```

## 安全与部署说明

- JWT 密钥、数据库口令、AI key 均不入库：`backend/config/*.yml`（gitignore）或环境变量 `CODEHUB_JWT_SECRET` / `CODEHUB_DB_PASSWORD` / `CODEHUB_AI_KEY`
- 开发态 CORS 仅允许 `localhost:5173` 与 `127.0.0.1:5173`；MCP 端点 `/api/mcp`（JSON-RPC，Bearer 认证）与 API 同源同权限；生产建议同源部署（nginx 反代前端 + 后端）
- 生产部署务必启用 HTTPS（Basic 认证与 JWT 在明文 HTTP 下可被嗅探），HSTS 由反代层添加；JWT 存于 localStorage，属已知权衡（XSS 面由 CSP/转义收敛），高安全场景可改 httpOnly Cookie
- 曾进入 git 历史的密钥须在服务商侧轮换；JWT 密钥更换后旧令牌全部失效；令牌在账号注销后立即失效（每次请求校验用户存在）
- 登录/注册有单 IP 限流（20 次/分钟）；Git Basic 认证失败限流（单 IP 5 分钟 20 次）；教练/AI 评审有单用户频率限制（12/分钟、6/分钟）；AI 状态为单进程内存，适用于单实例私有化部署

## 许可证

[MIT](LICENSE)