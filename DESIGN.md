---
version: alpha
name: CodeHub-design-system
description: 面向高校课程设计小组的深色开发者工具设计系统——深蓝黑画布、Linear 式靛蓝主操作、GitHub Dark 语义色、JetBrains Mono 代码与标识、克制留白与微光质感，常规页面保持专业克制，仅星图视图使用宇宙主题。

colors:
  primary: "#6366f1"
  primary-action: "#5e6ad2"
  primary-hover: "#6b74e0"
  primary-bright: "#818cf8"
  accent: "#22d3ee"
  on-primary: "#ffffff"
  canvas: "#0b0e14"
  surface-soft: "#0f131c"
  surface-card: "#131722"
  surface-hover: "#171c2a"
  ink: "#e6edf3"
  muted: "#8b949e"
  hairline: "#1f2633"
  hairline-strong: "#2c3547"
  success: "#238636"
  success-bright: "#3fb950"
  warning: "#fbbf24"
  danger: "#da3633"
  danger-bright: "#f85149"
  on-danger: "#ffffff"

typography:
  display-lg:
    fontFamily: '-apple-system, "Segoe UI", "Microsoft YaHei", sans-serif'
    fontSize: 36px
    fontWeight: 700
    lineHeight: 1.2
    letterSpacing: 0.5px
  heading-lg:
    fontFamily: '-apple-system, "Segoe UI", "Microsoft YaHei", sans-serif'
    fontSize: 22px
    fontWeight: 700
    lineHeight: 1.3
    letterSpacing: 0.2px
  heading-md:
    fontFamily: '-apple-system, "Segoe UI", "Microsoft YaHei", sans-serif'
    fontSize: 18px
    fontWeight: 600
    lineHeight: 1.4
    letterSpacing: 0.2px
  body-md:
    fontFamily: '-apple-system, "Segoe UI", "Microsoft YaHei", sans-serif'
    fontSize: 14px
    fontWeight: 400
    lineHeight: 1.6
    letterSpacing: 0px
  body-sm:
    fontFamily: '-apple-system, "Segoe UI", "Microsoft YaHei", sans-serif'
    fontSize: 13px
    fontWeight: 400
    lineHeight: 1.6
    letterSpacing: 0px
  caption:
    fontFamily: '-apple-system, "Segoe UI", "Microsoft YaHei", sans-serif'
    fontSize: 12px
    fontWeight: 500
    lineHeight: 1.4
    letterSpacing: 0px
  stat-num:
    fontFamily: '-apple-system, "Segoe UI", "Microsoft YaHei", sans-serif'
    fontSize: 26px
    fontWeight: 700
    lineHeight: 1.2
    letterSpacing: 0px
  button-md:
    fontFamily: '-apple-system, "Segoe UI", "Microsoft YaHei", sans-serif'
    fontSize: 14px
    fontWeight: 500
    lineHeight: 1.25
    letterSpacing: 0px
  code-md:
    fontFamily: '"JetBrains Mono", Consolas, "Courier New", monospace'
    fontSize: 13px
    fontWeight: 400
    lineHeight: 1.6
    letterSpacing: 0px
  code-sm:
    fontFamily: '"JetBrains Mono", Consolas, "Courier New", monospace'
    fontSize: 12.5px
    fontWeight: 400
    lineHeight: 1.6
    letterSpacing: 0px

rounded:
  none: 0px
  xs: 4px
  sm: 6px
  md: 8px
  lg: 10px
  xl: 12px
  xxl: 14px
  full: 9999px

spacing:
  xxs: 2px
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 20px
  xxl: 28px
  section: 56px

components:
  button-primary:
    backgroundColor: "{colors.primary-action}"
    textColor: "{colors.on-primary}"
    typography: "{typography.button-md}"
    rounded: "{rounded.md}"
    padding: "5px 14px"
    height: 32px
  button-primary-hover:
    backgroundColor: "{colors.primary-hover}"
    textColor: "{colors.on-primary}"
    typography: "{typography.button-md}"
    rounded: "{rounded.md}"
  button-secondary:
    backgroundColor: "{colors.surface-hover}"
    textColor: "{colors.ink}"
    typography: "{typography.button-md}"
    rounded: "{rounded.md}"
    padding: "5px 14px"
    height: 32px
  button-secondary-hover:
    backgroundColor: "{colors.surface-card}"
    textColor: "{colors.on-primary}"
    typography: "{typography.button-md}"
    rounded: "{rounded.md}"
  button-danger:
    backgroundColor: "{colors.danger}"
    textColor: "{colors.on-danger}"
    typography: "{typography.button-md}"
    rounded: "{rounded.md}"
    padding: "5px 14px"
    height: 32px
  button-success:
    backgroundColor: "{colors.success}"
    textColor: "{colors.on-primary}"
    typography: "{typography.button-md}"
    rounded: "{rounded.md}"
    padding: "5px 14px"
    height: 32px
  text-input:
    backgroundColor: "{colors.surface-soft}"
    textColor: "{colors.ink}"
    typography: "{typography.body-md}"
    rounded: "{rounded.md}"
    padding: "8px 12px"
    height: 36px
  text-input-focused:
    backgroundColor: "{colors.surface-soft}"
    textColor: "{colors.ink}"
    typography: "{typography.body-md}"
    rounded: "{rounded.md}"
  card-default:
    backgroundColor: "{colors.surface-card}"
    textColor: "{colors.ink}"
    typography: "{typography.body-md}"
    rounded: "{rounded.lg}"
    padding: "{spacing.xl}"
  card-interactive:
    backgroundColor: "{colors.surface-card}"
    textColor: "{colors.ink}"
    typography: "{typography.body-md}"
    rounded: "{rounded.lg}"
    padding: "{spacing.lg}"
  badge-success:
    backgroundColor: "{colors.success}"
    textColor: "{colors.on-primary}"
    typography: "{typography.caption}"
    rounded: "{rounded.sm}"
    padding: "2px 8px"
  badge-danger:
    backgroundColor: "{colors.danger}"
    textColor: "{colors.on-danger}"
    typography: "{typography.caption}"
    rounded: "{rounded.sm}"
    padding: "2px 8px"
  badge-info:
    backgroundColor: "{colors.surface-hover}"
    textColor: "{colors.muted}"
    typography: "{typography.caption}"
    rounded: "{rounded.sm}"
    padding: "2px 8px"
  topbar-nav:
    backgroundColor: "{colors.canvas}"
    textColor: "{colors.ink}"
    typography: "{typography.body-sm}"
    rounded: "{rounded.none}"
    height: 52px
  code-block:
    backgroundColor: "{colors.surface-soft}"
    textColor: "{colors.ink}"
    typography: "{typography.code-md}"
    rounded: "{rounded.md}"
    padding: "14px"
---

# CodeHub 设计系统（DESIGN.md）

## Overview

CodeHub 是私有化部署的高校小组代码托管与评审平台（3~5 人小团队、Git 新手、含教师视角）。视觉上采用 **深色开发者工具**语言：以 `{colors.canvas}` 为画布、`{colors.surface-card}` 卡片浮起、`{colors.primary-action}` 靛蓝主操作、`{colors.accent}` 青色点缀，参考 Linear / Vercel / GitHub Dark 的克制专业质感。

设计原则：

1. **克制专业优先**：常规页面只使用深色面 + 细边框 + 微光层次，不额外堆叠装饰；宇宙/星空主题仅限用户认可的星图视图（提交图谱与星图工作台）。
2. **层级靠面与线，不靠重阴影**：卡片用 1px `{colors.hairline}` 边框叠加内高光与柔和投影，悬停上浮 2px 并出现靛蓝光环。
3. **代码与数据用等宽**：SHA、分支名、文件路径、Diff、代码块使用 `{typography.code-md}` / `{typography.code-sm}` 与 `{typography.stat-num}` 等宽数字。
4. **新手友好**：关键操作附近提供解释性文案与指引链接（`/guide`、`/coach`），文案用中文大白话，避免未解释的 Git 术语。
5. **全离线**：字体（JetBrains Mono woff2）、图标（Lucide 构建期编译）、ECharts 均本地打包，不依赖外部 CDN。

## Colors

- **品牌与主操作**：`{colors.primary}` 用于强调、标签与链接；按钮实心主操作使用更收敛的 `{colors.primary-action}`，悬停 `{colors.primary-hover}`，文字/图标高亮用 `{colors.primary-bright}`。`{colors.accent}` 仅作小面积点缀（渐变第二色、光标、成功提示图标）。
- **画布与面**：页面底色 `{colors.canvas}`；输入框、表格头、代码块、副面板用 `{colors.surface-soft}`；卡片 `{colors.surface-card}`（顶部带轻微径向靛蓝微光与纵向渐变）；悬停/选中面 `{colors.surface-hover}`。
- **文字**：主文字 `{colors.ink}`；元信息、说明、时间戳、表头用 `{colors.muted}`；不要用纯白做正文。
- **边框**：常规分隔 `{colors.hairline}`，可交互边框/输入框/按钮描边 `{colors.hairline-strong}`。
- **语义色**：成功/合并/公开使用 `{colors.success}`（悬停/亮色 `{colors.success-bright}`），危险/删除/拒绝使用 `{colors.danger}`（亮色 `{colors.danger-bright}`），警告/评审中使用 `{colors.warning}`。语义色只用于状态、按钮和 Diff 增删，不挪作装饰。
- **Diff 专用色**：新增行背景 `rgba(46,160,67,.15)`、删除行 `rgba(248,81,73,.15)`、hunk 头 `rgba(56,139,253,.15)`，行号底色加深一档（见 `style.css` 的 `.diff-*`）。
- **星图专用色**：靛蓝 `#6366f1`（开放 PR 连线）、琥珀 `#fbbf24`（评审中连线）、标签 `#fbbf24`；该组颜色仅存在于 `CommitGraph.vue` / `GraphWorkbench.vue` 的深空场景中。

## Typography

- 页面标题用 `{typography.heading-lg}`；卡片/区块标题用 `{typography.heading-md}`；登录品牌大标题用 `{typography.display-lg}`。
- 正文与表单用 `{typography.body-md}`；次要说明、元信息、表格单元格用 `{typography.body-sm}`；标签、表头、时间戳等辅助信息用 `{typography.caption}`。
- 统计数字用 `{typography.stat-num}`，并启用 `font-variant-numeric: tabular-nums`。
- 代码、Diff、SHA、分支/标签名、文件路径用 `{typography.code-md}` / `{typography.code-sm}`（JetBrains Mono）。
- 字重只使用 400 / 500 / 600 / 700，不引入额外字重。

## Layout

- 内容容器宽 `1140px`（`.page` 居中），页面内边距 `28px 16px 56px`；表单类窄页面限制在 `640px`~`820px`。
- 卡片内边距 `{spacing.xl}`（20px），卡片间距 `{spacing.lg}`（16px）；表格行与列表项保持紧凑密度。
- 统计条 `.stat-strip` 为 4 列网格（数据展示不做卡片外观，避免与可点击卡片混淆），≤720px 折成 2 列。
- 仓库卡片网格 `repeat(auto-fill, minmax(320px, 1fr))`，间距 `14px`。
- 顶栏高度约 52px，sticky 且毛玻璃（`backdrop-filter: blur(12px)`），内容与 `.page` 同宽对齐。
- 使用 `{spacing.xs}`~`{spacing.xxl}` 间距阶梯，避免随意写 px。

## Elevation & Depth

- 卡片：`inset 0 1px 0 rgba(255,255,255,.05)` 顶内高光 + `0 1px 2px rgba(0,0,0,.4)` + `0 10px 28px rgba(0,0,0,.22)` 柔投影。
- 可交互卡片悬停：`translateY(-2px)` + `0 10px 32px rgba(0,0,0,.5)` + 1px 靛蓝光环 `rgba(99,102,241,.16)` + 外发光 `rgba(99,102,241,.12)`。
- 按钮悬停：主按钮/语义按钮出现对应色的 1px 光环与轻微外发光；次要按钮边框提亮为 `#3b4a6b` 并带靛蓝微光。
- 弹层：Element Plus 弹窗/dropdown 默认阴影 + `1px {colors.hairline}` 描边；全屏星图 overlay 使用 `z-index: 1500`（高于顶栏 100，低于 EP 弹层 2000+）。
- 顶部导航背景 `rgba(11,14,20,.88)` + blur。

## Shapes

- 卡片与仓库卡片 `{rounded.lg}`（10px）；按钮、输入框、选择器、表格行内元素 `{rounded.md}`（8px）；标签 `{rounded.sm}`（6px）；弹窗 `{rounded.xl}`（12px）；登录卡与品牌 Logo 16px（`{rounded.xxl}` 附近）。
- 圆形元素（头像、状态点、分页点）用 `{rounded.full}`；头像外圈为 `0 0 0 2px rgba(255,255,255,.06)`。
- 渐变：品牌渐变 `linear-gradient(135deg, #6366f1, #22d3ee)`，只用于 Logo、标签页激活条、引导横幅边框等小面积。

## Components

- **按钮**：以 Element Plus 为组件库，经全局 `.el-button--*` 覆盖映射到 tokens。主按钮 `{components.button-primary}` / 悬停 `{components.button-primary-hover}`；次按钮 `{components.button-secondary}` / 悬停 `{components.button-secondary-hover}`；成功 `{components.button-success}`、危险 `{components.button-danger}`。必须具备默认、悬停、焦点可见（全局 `:focus-visible` 2px `{colors.primary-bright}` 外描边）、禁用、加载态。
- **输入框/文本域**：`{components.text-input}`，聚焦态 `{components.text-input-focused}`，圆角 `{rounded.md}`，背景 `{colors.surface-soft}`；文本域代码字体用 `.mono-input`。
- **卡片**：`.card` 使用 `{components.card-default}`；仓库卡片 `.repo-card` 使用 `{components.card-interactive}`，整体可点且带悬停上浮。
- **标签/徽章**：`.el-tag` 使用 `{rounded.sm}`；语义映射 `{components.badge-success}` / `{components.badge-danger}` / `{components.badge-info}`。
- **表格**：表头背景 `{colors.surface-soft}`、表头文字 `{colors.muted}`、行悬停 `{colors.surface-hover}`，数字列等宽；整行可点的列表加 `.row-link` 并 `cursor: pointer`。
- **顶部导航**：`{components.topbar-nav}`，含 Logo、产品名、标语、Git 教练/新手指引入口、新建仓库、通知徽章、用户菜单。
- **代码块/Diff**：`{components.code-block}`；Diff 文件头深色条、行号列 44px 固定宽、可评论行号 hover 显示 `+`（`.ln-click`）。
- **反馈**：空态用 `el-empty`，加载用 `v-loading`，危险操作前用 `ElMessageBox.confirm`，成功/警告用 `ElMessage`。
- **导航与页签**：仓库页 9 个图标标签页（代码/提交/分支/星图/合并请求/任务/成员/统计/日志/设置），激活文字 `{colors.primary-bright}`，底部激活条为品牌渐变。

## Do's and Don'ts

Do:

- 用语义化 token（`var(--primary)`、`var(--border)`、`var(--muted)` 等）表达颜色与边框；新增颜色先补到 `style.css` 的 `:root`，再在 DESIGN.md 登记。
- 复用 Element Plus 组件与全局覆盖样式，通用交互状态在 `style.css` 统一处理。
- 保持键盘焦点可见；所有可点击行、卡片、按钮都提供 hover/active 反馈。
- 列表页提供空态、加载态、错误重试；危险操作二次确认。
- 等宽字体仅用于代码、Diff、SHA、路径、分支名与数字指标。

Don't:

- 不要在其他页面重启宇宙/星空主题装饰（星座、深空渐变、流星等曾整体被否决）；星空只属于星图视图与 `starSky.js`。
- 不要在功能组件内新增一次性 hex/rgb 颜色或一次性阴影；需要时先提升为 token。
- 不要用纯白正文或过亮分隔线破坏深色层级。
- 不要把分支名/标签名放进 URL 路径段（含 `/` 会被 Tomcat 拒绝），界面交互也用查询参数或请求体。
- 不要在组件里写匿名/无解释的 Git 术语，新手向文案要配指引或教练入口。

## Responsive Behavior

- 断点：`720px`（顶栏隐藏标语、统计条折 2 列、`.page` 水平内边距 16px）、`900px`（统计图表单列）。
- 仓库卡片网格在窄屏自动单列（`minmax(320px, 1fr)`）；表格容器在窄屏允许横向滚动，不挤压列宽。
- 触控目标最小高度 32px（小按钮）/ 36px（输入框），主要 CTA 使用 `size="large"` 时 40px。
- 星图与全屏工作台在窄屏需要进一步验证（当前以桌面 1280+ 为主场景），属已知缺口。

## Known Gaps

- `needs-design-decision`：是否引入统一的间距/圆角/字号 CSS 变量体系（目前圆角与字号仍有少量硬编码值）。
- `needs-design-decision`：移动端（≤480px）顶栏在登录后信息较密（教练、指引、新建、通知、用户菜单），是否需要折叠菜单。
- `needs-design-decision`：多个页面使用内联 `style` 做布局微调（如 `style="margin-top:8px"`），后续是否收敛为工具类或组件 props。
- `needs-design-decision`：仓库页 9 个 tab 在小屏的横向滚动/折叠策略。
