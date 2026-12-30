---
version: alpha
name: CodeHub-design-system
description: 面向高校课程设计小组的深色开发者工具设计系统——中性石墨黑画布、单一孔雀青（松石绿）主题色、GitHub Dark 语义色、JetBrains Mono 代码与标识、克制留白与微光质感，提交图谱与常规页面共用同一套设计系统。

colors:
  primary: "#2bb8a8"
  primary-action: "#0c7c70"
  primary-hover: "#0d8376"
  primary-bright: "#5eead4"
  accent: "#7de8d8"
  on-primary: "#ffffff"
  canvas: "#0a0b0d"
  surface-soft: "#111216"
  surface-card: "#16171b"
  surface-hover: "#1c1d22"
  ink: "#f2f3f5"
  muted: "#9ca1ac"
  hairline: "#24252b"
  hairline-strong: "#34363f"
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

CodeHub 是私有化部署的高校小组代码托管与评审平台（3~5 人小团队、Git 新手、含教师视角）。视觉上采用 **深色开发者工具**语言：以 `{colors.canvas}` 中性石墨黑为画布、`{colors.surface-card}` 卡片浮起、`{colors.primary-action}` 孔雀青（松石绿）主操作、`{colors.accent}` 薄荷青点缀，参考 Linear / Vercel / GitHub Dark 的克制专业质感。

设计原则：

1. **克制专业优先**：常规页面与提交图谱统一使用中性面 + 细边框 + 微光层次，不堆叠星空、星云、霓虹发光或装饰性动画；图谱以静态线框、节点与低饱和泳道表达提交关系（`/repo/:id/graph`，不再在分支页重复提供图谱切换）。
2. **层级靠面与线，不靠重阴影**：卡片用 1px `{colors.hairline}` 边框叠加内高光与柔和投影，悬停上浮 2px 并微亮边框。
3. **代码与数据用等宽**：SHA、分支名、文件路径、Diff、代码块使用 `{typography.code-md}` / `{typography.code-sm}` 与 `{typography.stat-num}` 等宽数字。
4. **新手友好**：关键操作附近提供解释性文案与指引链接（`/guide`、`/coach`），文案用中文大白话，避免未解释的 Git 术语。
5. **全离线**：字体（JetBrains Mono woff2）、图标（Lucide 构建期编译）、ECharts 均本地打包，不依赖外部 CDN。

## Colors

- **品牌与主操作**：`{colors.primary}`（孔雀青 / 松石绿）用于强调、标签与链接；按钮实心主操作使用更收敛的 `{colors.primary-action}`（白字对比度 ≈ 5:1），悬停 `{colors.primary-hover}`，文字/图标高亮用 `{colors.primary-bright}`。`{colors.accent}`（薄荷青）仅作小面积点缀（渐变第二色、光标、指引小标识）；主界面强调色统一归到同一青色（松石绿）色相，不再混用紫色或亮青。
- **画布与面**：页面底色 `{colors.canvas}`（中性石墨黑）；输入框、表格头、代码块、副面板用 `{colors.surface-soft}`；卡片 `{colors.surface-card}`（纯面 + 顶部 1px 内高光，不加径向/纵向渐变）；悬停/选中面 `{colors.surface-hover}`。
- **文字**：主文字 `{colors.ink}`；元信息、说明、时间戳、表头用 `{colors.muted}`；不要用纯白做正文。
- **边框**：常规分隔 `{colors.hairline}`，可交互边框/输入框/按钮描边 `{colors.hairline-strong}`。
- **半透明色与代码色**：主题/状态半透明底统一用 `style.css` 的 RGB 令牌拼 `rgba(var(--primary-rgb), α)`、`--primary-bright-rgb`、`--info-rgb`、`--warning-rgb`、`--success-rgb`、`--danger-rgb`、`--diff-add-rgb`；禁止在视图里写死旧靛蓝/亮青 RGB。代码块文字用 `--code-fg`，删除强调文字用 `--danger-soft`。ECharts 等 Canvas 图表在运行时通过 `getComputedStyle(document.documentElement)` 读取这些 CSS 变量，不在 JS 内复制色表。
- **语义色**：成功/合并/公开使用 `{colors.success}`（悬停/亮色 `{colors.success-bright}`），危险/删除/拒绝使用 `{colors.danger}`（亮色 `{colors.danger-bright}`），警告/评审中使用 `{colors.warning}`。语义色只用于状态、按钮和 Diff 增删，不挪作装饰（工作台统计图标统一用主题青浅底，不用四色区分）。
- **Diff 专用色**：新增行背景 `rgba(46,160,67,.15)`、删除行 `rgba(248,81,73,.15)`、hunk 头 `rgba(56,139,253,.15)`，行号底色加深一档（见 `style.css` 的 `.diff-*`）。
- **提交图谱专用色**：默认分支主线孔雀青 `#2bb8a8`；其他泳道使用低饱和辅助色（雾蓝 `#6b8fd6`、沙金 `#c49a5f`、苔绿 `#7aa874`、灰粉 `#b9798c`、灰紫 `#9386c4` 等）；PR 连线开放态 `#2bb8a8`、评审中 `#fbbf24`；标签徽章琥珀 `#fbbf24`。该组颜色仅存在于 `CommitGraph.vue` / `GraphWorkbench.vue`，不使用霓虹发光或星空背景。

## Typography

- 页面标题用 `{typography.heading-lg}`；卡片/区块标题用 `{typography.heading-md}`；登录品牌大标题用 `{typography.display-lg}`。
- 正文与表单用 `{typography.body-md}`；次要说明、元信息、表格单元格用 `{typography.body-sm}`；标签、表头、时间戳等辅助信息用 `{typography.caption}`。
- 统计数字用 `{typography.stat-num}`，并启用 `font-variant-numeric: tabular-nums`。
- 代码、Diff、SHA、分支/标签名、文件路径用 `{typography.code-md}` / `{typography.code-sm}`（JetBrains Mono）。
- 字重只使用 400 / 500 / 600 / 700，不引入额外字重。
- 字号阶梯已沉淀为 `style.css` 的 CSS 变量：`--text-2xs(11px)`、`--text-xs(12px)`、`--text-sm(13px)`、`--text-md(14px)`、`--text-base(15px)`、`--text-lg(16px)`、`--text-xl(18px)`、`--text-2xl(22px)`、`--text-stat(26px)`、`--text-3xl(28px)`、`--text-4xl(36px)`；新增样式优先引用变量。

## Layout

- 内容容器宽 `1140px`（`.page` 居中），页面内边距 `28px 16px 56px`；表单类窄页面限制在 `640px`~`820px`。
- 卡片内边距 `{spacing.xl}`（20px），卡片间距 `{spacing.lg}`（16px）；表格行与列表项保持紧凑密度。
- 统计条 `.stat-strip` 为 4 列网格（数据展示不做卡片外观，避免与可点击卡片混淆），≤720px 折成 2 列。
- 首页（Dashboard）采用编辑式双栏布局：左侧主列含报头（日期 eyebrow + 大字号问候 + 主操作）与仓库索引列表（`.repo-panel` + `.repo-row`，单容器细线分隔）；右侧 288px 侧栏含 2×2 概览指标与新手路径卡片，桌面端 `position: sticky; top: 72px`；≤900px 合并为单列。
- 顶栏高度约 52px，sticky 且毛玻璃（`backdrop-filter: blur(12px)`），内容与 `.page` 同宽对齐。
- 使用 `{spacing.xs}`~`{spacing.xxl}` 间距阶梯，避免随意写 px；全局间距变量为 `--space-1(4px)` ~ `--space-8(56px)`，核心页面样式优先引用。

## Elevation & Depth

- 卡片：`inset 0 1px 0 rgba(255,255,255,.05)` 顶内高光 + `0 1px 2px rgba(0,0,0,.4)` + `0 10px 28px rgba(0,0,0,.22)` 柔投影。
- 仓库行悬停：背景切 `{colors.surface-hover}`，仓库名与右箭头变为 `{colors.primary-bright}`，箭头右移 2px（160ms `--ease-out`）；`.card` 自身保持静态。
- 按钮悬停：主按钮/语义按钮保留 1px 对应色光环与内高光，不再出现扩散外发光；次要按钮边框提亮为 `#484b57` 并带青色微光。
- **提交图谱画布**：画布为 `var(--bg-soft)` 圆角面板，叠加 22px 间距的淡点阵（`rgba(255,255,255,.05)`）；节点可自由拖动，连线为自动重算的平滑贝塞尔曲线（无动画流光）；画布提供“重置布局”按钮，全屏 overlay 使用 `z-index: 1500`（高于顶栏 100，低于 EP 弹层 2000+）。
- 顶部导航背景 `rgba(10,11,13,.88)` + blur。

## Shapes

- 卡片与仓库索引面板 `{rounded.lg}`（10px）；按钮、输入框、选择器、表格行内元素 `{rounded.md}`（8px）；标签 `{rounded.sm}`（6px）；弹窗 `{rounded.xl}`（12px）；登录卡与品牌 Logo 16px（`{rounded.xxl}` 附近）。
- 圆角阶梯已沉淀为 CSS 变量：`--radius-xs(4px)`、`--radius-sm(6px)`、`--radius-md(8px)`、`--radius-lg(10px)`、`--radius-xl(12px)`、`--radius-xxl(16px)`、`--radius-full(999px)`，`--radius` 为 `--radius-lg` 别名。
- 圆形元素（头像、状态点、分页点）用 `{rounded.full}`；头像外圈为 `0 0 0 2px rgba(255,255,255,.06)`。
- 渐变：UI 主渐变 `--gradient: linear-gradient(135deg, #5eead4, #21ae9f)`（同色相薄荷青→孔雀青），用于标签页激活条、引导横幅边框、引导页 CTA 等小面积；品牌 Logo（顶栏/登录）使用更立体的 3 段渐变 `linear-gradient(145deg, #7ff0e0 0%, #2bb8a8 45%, #0f7d72 100%)` + 内高光，专属品牌资产不复用为通用渐变。

## Components

- **按钮**：以 Element Plus 为组件库，经全局 `.el-button--*` 覆盖映射到 tokens。主按钮 `{components.button-primary}` / 悬停 `{components.button-primary-hover}`；次按钮 `{components.button-secondary}` / 悬停 `{components.button-secondary-hover}`；成功 `{components.button-success}`、危险 `{components.button-danger}`。必须具备默认、悬停、焦点可见（全局 `:focus-visible` 2px `{colors.primary-bright}` 外描边）、禁用、加载态。
- **输入框/文本域**：`{components.text-input}`，聚焦态 `{components.text-input-focused}`，圆角 `{rounded.md}`，背景 `{colors.surface-soft}`；文本域代码字体用 `.mono-input`。
- **卡片**：`.card` 使用 `{components.card-default}`；首页仓库列表为索引面板 `.repo-panel`，内部 `.repo-row` 整行可点（`role="link"` + Enter/Space），悬停背景变化且箭头右移。
- **标签/徽章**：`.el-tag` 使用 `{rounded.sm}`；语义映射 `{components.badge-success}` / `{components.badge-danger}` / `{components.badge-info}`。
- **表格**：表头背景 `{colors.surface-soft}`、表头文字 `{colors.muted}`、行悬停 `{colors.surface-hover}`，数字列等宽；整行可点的列表加 `.row-link` 并 `cursor: pointer`。
- **顶部导航**：`{components.topbar-nav}`，含 Logo、产品名、标语、Git 教练/新手指引入口、新建仓库、通知徽章、用户菜单。
- **代码块/Diff**：`{components.code-block}`；Diff 文件头深色条、行号列 44px 固定宽、可评论行号 hover 显示 `+`（`.ln-click`）。
- **反馈**：空态用 `el-empty`，加载用 `v-loading`，危险操作前用 `ElMessageBox.confirm`，成功/警告用 `ElMessage`。
- **导航与页签**：仓库页图标标签页（代码/提交/提交图谱/分支标签/合并请求/任务/成员/统计/日志/设置），提交图谱紧邻“提交”；激活文字 `{colors.primary-bright}`，底部激活条为品牌渐变。

## Do's and Don'ts

Do:

- 用语义化 token（`var(--primary)`、`var(--border)`、`var(--muted)` 等）表达颜色与边框；新增颜色先补到 `style.css` 的 `:root`，再在 DESIGN.md 登记；半透明色用 `rgba(var(--*-rgb), α)`，Canvas 图表从 CSS 变量读取色值。
- 统一使用全局动效约定：显式声明过渡属性（禁止 `transition: all`），颜色过渡 150ms `ease`，位移/缩放入口 160–180ms `var(--ease-out)`，并配套 `prefers-reduced-motion` 与 hover 指针门控。
- 复用 Element Plus 组件与全局覆盖样式，通用交互状态在 `style.css` 统一处理。
- 保持键盘焦点可见；所有可点击行、卡片、按钮都提供 hover/active 反馈。
- 列表页提供空态、加载态、错误重试；危险操作二次确认。
- 等宽字体仅用于代码、Diff、SHA、路径、分支名与数字指标。

Don't:

- 不要在界面中使用星空/星云/流星/霓虹发光滤镜等装饰（提交图谱也已改为与常规页面同令牌的克直线框图谱）。
- 不要在功能组件内新增一次性 hex/rgb 颜色或一次性阴影；需要时先提升为 token。
- 不要用纯白正文或过亮分隔线破坏深色层级。
- 不要把分支名/标签名放进 URL 路径段（含 `/` 会被 Tomcat 拒绝），界面交互也用查询参数或请求体。
- 不要在组件里写匿名/无解释的 Git 术语，新手向文案要配指引或教练入口。

## Responsive Behavior

- 断点：`720px`（顶栏隐藏标语、统计条折 2 列、`.page` 水平内边距 16px）、`900px`（统计图表单列）。
- 首页在窄屏自动折叠为单列：≤900px 侧栏取消 sticky 排到列表之后；≤640px 报头标题降至 30px、仓库行折行、搜索框占满宽度；表格容器在窄屏允许横向滚动，不挤压列宽。
- 触控目标最小高度 32px（小按钮）/ 36px（输入框），主要 CTA 使用 `size="large"` 时 40px。
- 提交图谱与全屏工作台在窄屏需要进一步验证（当前以桌面 1280+ 为主场景），属已知缺口。

## Acceptable Exceptions

以下硬编码色/内联样式为设计认可的例外，不强制转为语义令牌（与 `design.qa.yaml` 的债务阈值对应）：

- **图形数据色**：`CommitGraph.vue` 泳道调色板（主线孔雀青 `#2bb8a8` + 雾蓝/沙金/苔绿/灰粉/灰紫等低饱和辅助色，及 SVG marker/选中环）、`Guide.vue` 交互 SVG 中的 PR 状态/角色色（与语义令牌同值）、`Avatar.vue` 身份色板（用户名哈希着色）。
- **品牌立体标**：顶栏/登录 Logo 的 3 段渐变 `#7ff0e0 → #2bb8a8 → #0f7d72` 与内高光，属专属品牌资产。
- **中性遮罩/阴影**：黑白 rgba（阴影、内高光、毛玻璃）及 `rgba(var(--*-rgb), α)` 半透明主题色；Diff 增删/hunk 背景使用 `--diff-add-rgb`、`--danger-rgb`、`--info-rgb`。
- **内联 style**：仅用于动态坐标/尺寸（图谱节点与标签定位、Avatar 尺寸、SVG 属性绑定）和少量布局微调（margin/font-size）。

新增硬编码色或内联样式前，先归入上述例外或提升为 `style.css` 的 `:root` 令牌。

## Known Gaps

- `needs-design-decision`：字号/圆角/间距 CSS 变量阶梯已建立并在全局样式、Dashboard、Guide、Coach、CommitGraph 等核心页面落地，剩余历史页面局部 px 可继续渐进收敛。
- `needs-design-decision`：移动端（≤480px）顶栏在登录后信息较密（教练、指引、新建、通知、用户菜单），是否需要折叠菜单。
- `needs-design-decision`：多个页面使用内联 `style` 做布局微调（如 `style="margin-top:8px"`），后续是否收敛为工具类或组件 props。
- `needs-design-decision`：仓库页 9 个 tab 在小屏的横向滚动/折叠策略。
- `.design-qa/reports/` 中 design-debt 与 design-md 报告已于 2026-12-30 刷新；完整截图/a11y 基线与 DESIGN_QA_REPORT.md 仍为 2026-12-29，需在修复插件脚本 Windows 路径问题后重跑。
