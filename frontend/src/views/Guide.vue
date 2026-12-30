<template>
  <div class="page guide">
    <!-- Hero -->
    <div class="guide-hero">
      <div class="hero-glow"></div>
      <div class="hero-kicker mono">CODEHUB · 新手指引</div>
      <h1>不懂 Git？<span class="grad-text">从这里开始。</span></h1>
      <p class="hero-sub">
        CodeHub 是你们团队自己的「小 GitHub」：存代码、看改动、互相评审。
        下面用动画和大白话，把仓库、提交、分支和合并请求讲明白——不需要任何 Git 基础。
      </p>
      <div class="hero-chips">
        <a href="#demo" class="chip">▶ 动画演示</a>
        <a href="#workflow" class="chip">① 跟着做一遍</a>
        <a href="#pr" class="chip">② PR 状态机</a>
        <a href="#terms" class="chip">③ 术语速查</a>
        <router-link to="/coach" class="chip">④ 问 Git 教练</router-link>
      </div>
    </div>

    <!-- 交互式动画 -->
    <section id="demo" class="card demo-card">
      <div class="sec-head">
        <h2>一次完整的协作，长什么样</h2>
        <span class="muted">点「下一步」，看两个开发者如何用分支 + PR 协作</span>
      </div>

      <svg class="git-svg" viewBox="0 0 660 240" aria-label="Git 提交图动画">
        <defs>
          <linearGradient id="mergeGrad" x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stop-color="#5eead4" /><stop offset="1" stop-color="#21ae9f" />
          </linearGradient>
          <marker id="arrowCyan" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
            <path d="M0,0 L10,5 L0,10 z" fill="#5eead4" />
          </marker>
        </defs>

        <!-- 泳道提示 -->
        <text x="648" y="84" text-anchor="end" class="lane-label">feature 分支</text>
        <text x="648" y="174" text-anchor="end" class="lane-label">master 主线</text>

        <!-- 连线 -->
        <path v-for="e in edges" :key="e.id" :d="e.d" pathLength="1"
              class="edge" :class="[e.lane, { on: step >= e.at }]" />

        <!-- 分支创建指示（仅第 3 步） -->
        <line x1="260" y1="58" x2="260" y2="155" class="branch-hint" :class="{ on: step === 3 }" />

        <!-- PR 请求箭头 -->
        <path d="M440,94 C440,140 468,168 512,170" class="pr-arrow" :class="{ on: step >= 7 }"
              marker-end="url(#arrowCyan)" />
        <g class="pr-pill" :class="[prPhase, { on: step >= 7 }]">
          <rect x="437" y="106" width="88" height="22" rx="11" />
          <text x="481" y="121" text-anchor="middle">{{ prLabel }}</text>
        </g>
        <g class="review-bubble" :class="{ on: step === 8 }">
          <rect x="530" y="98" width="96" height="24" rx="7" />
          <path d="M544,122 l6,9 l4,-9 z" />
          <text x="578" y="114" text-anchor="middle">行级评论 ✎</text>
        </g>

        <!-- 提交节点 -->
        <g v-for="n in nodes" :key="n.id" class="gnode" :class="[n.lane, { on: step >= n.at }]">
          <circle v-if="n.id === 'M'" :cx="n.x" :cy="n.y" r="22" class="merge-halo" />
          <circle :cx="n.x" :cy="n.y" :r="n.id === 'M' ? 16 : 13" class="gdot" />
          <text :x="n.x" :y="n.y + 4" text-anchor="middle" class="gtext">{{ n.id }}</text>
        </g>

        <!-- 分支指针 -->
        <g class="branch-pill master-pill" :style="{ transform: `translate(${masterHeadX}px, 198px)` }">
          <rect x="-33" y="0" width="66" height="20" rx="10" />
          <text x="0" y="14" text-anchor="middle">master</text>
        </g>
        <g v-if="featureHeadX" class="branch-pill feature-pill" :style="{ transform: `translate(${featureHeadX}px, 36px)` }">
          <rect x="-36" y="0" width="72" height="20" rx="10" />
          <text x="0" y="14" text-anchor="middle">feature</text>
        </g>
      </svg>

      <!-- 步骤控制 -->
      <div class="demo-controls">
        <el-button size="small" :disabled="step === 0" @click="goto(step - 1)">上一步</el-button>
        <div class="dots">
          <span v-for="(s, i) in steps" :key="i" class="dot" :class="{ active: i === step, done: i < step }"
                :title="s.title" @click="goto(i)"></span>
        </div>
        <el-button v-if="step < steps.length - 1" size="small" type="primary" @click="goto(step + 1)">下一步 →</el-button>
        <el-button v-else size="small" type="primary" @click="goto(0)">重新演示</el-button>
        <el-button size="small" :type="playing ? 'warning' : 'default'" @click="playing = !playing">
          {{ playing ? '暂停' : '自动播放' }}
        </el-button>
      </div>

      <!-- 步骤解说 -->
      <Transition name="stepfade" mode="out-in">
        <div :key="step" class="step-panel">
          <div class="step-title">
            <span class="step-no mono">{{ step + 1 }} / {{ steps.length }}</span>
            <b>{{ steps[step].title }}</b>
          </div>
          <p class="step-talk">{{ steps[step].talk }}</p>
          <div v-if="steps[step].cmd" class="cmd-block">
            <span class="cmd-tag mono">终端命令</span>
            <pre class="mono">{{ steps[step].cmd }}</pre>
            <el-button size="small" class="copy-btn" @click="copy(steps[step].cmd)">复制</el-button>
          </div>
          <div v-else class="ui-block">
            <span class="cmd-tag ui mono">平台操作</span>
            <span>{{ steps[step].ui }}</span>
          </div>
        </div>
      </Transition>
    </section>

    <!-- 冲突可视化 -->
    <section id="conflict" class="card">
      <div class="sec-head">
        <h2>唯一需要人出场的时刻：冲突</h2>
        <span class="muted">两个人改了同一行，Git 不敢替你做主</span>
      </div>
      <div class="conflict-diagram">
        <div class="cfile base">
          <div class="cfile-head mono">app.js · 第 42 行（共同起点）</div>
          <pre class="mono">timeout = 30</pre>
        </div>
        <div class="cfile-arrow">↙ ↘</div>
        <div class="cfile-pair">
          <div class="cfile mine">
            <div class="cfile-head mono">你的分支改成了</div>
            <pre class="mono">timeout = <b>60</b></pre>
          </div>
          <div class="cfile theirs">
            <div class="cfile-head mono">队友的分支改成了</div>
            <pre class="mono">timeout = <b>90</b></pre>
          </div>
        </div>
        <div class="cfile-arrow">↓</div>
        <div class="cfile result">
          <div class="cfile-head mono">合并时 → 冲突（平台返回 409 + 冲突文件列表）</div>
          <pre class="mono">timeout = ???  该听谁的？</pre>
        </div>
      </div>
      <div class="conflict-fix">
        <b>怎么办？</b>四步解决：
        <span class="fix-step"><i>1</i>拉取最新主线 <code class="mono">git pull origin master</code></span>
        <span class="fix-step"><i>2</i>打开冲突文件，人工决定保留哪句（或都要）</span>
        <span class="fix-step"><i>3</i>重新提交并推送</span>
        <span class="fix-step"><i>4</i>回到 PR 页面再点合并</span>
        <div class="muted" style="margin-top:8px">演示仓库 alice/demo 的 PR#3 就是一个现成的冲突例子，可以点进去看平台如何拒绝合并。</div>
      </div>
    </section>

    <!-- 操作指引 -->
    <section id="workflow" class="card">
      <div class="sec-head">
        <h2>跟着做一遍：从建仓到合并</h2>
        <span class="muted">命令可直接复制，把仓库地址换成你自己的</span>
      </div>
      <div class="flow">
        <div v-for="(w, i) in workflow" :key="i" class="flow-step">
          <div class="flow-rail">
            <span class="flow-no">{{ i + 1 }}</span>
            <span v-if="i < workflow.length - 1" class="flow-line"></span>
          </div>
          <div class="flow-body">
            <div class="flow-title">
              <b>{{ w.title }}</b>
              <router-link v-if="w.link" :to="w.link" class="flow-link">{{ w.linkText }} →</router-link>
            </div>
            <p class="muted flow-desc">{{ w.desc }}</p>
            <div v-if="w.cmd" class="cmd-block">
              <pre class="mono">{{ w.cmd }}</pre>
              <el-button size="small" class="copy-btn" @click="copy(w.cmd)">复制</el-button>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- PR 状态机 -->
    <section id="pr" class="card">
      <div class="sec-head">
        <h2>一个 PR 的一生</h2>
        <span class="muted">点击状态节点，看它的含义和触发条件</span>
      </div>
      <svg class="pr-svg" viewBox="0 0 660 310" aria-label="PR 状态机">
        <defs>
          <marker id="arrowMuted" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="6.5" markerHeight="6.5" orient="auto-start-reverse">
            <path d="M0,0 L10,5 L0,10 z" class="arrow-muted" />
          </marker>
        </defs>
        <g class="pr-edges">
          <path d="M150,130 L240,130" marker-end="url(#arrowMuted)" />
          <text x="196" y="118" text-anchor="middle">他人评论/审核</text>
          <path d="M358,118 C420,100 436,62 470,62" marker-end="url(#arrowMuted)" />
          <text x="416" y="82" text-anchor="middle">通过 + 合并</text>
          <path d="M358,142 C420,160 436,200 470,200" marker-end="url(#arrowMuted)" />
          <text x="416" y="180" text-anchor="middle">审核拒绝</text>
          <path d="M120,152 C150,200 200,236 240,248" marker-end="url(#arrowMuted)" />
          <text x="152" y="208" text-anchor="middle">关闭</text>
          <path d="M300,152 L300,228" marker-end="url(#arrowMuted)" />
          <text x="312" y="196">关闭</text>
          <path d="M242,262 C160,274 80,230 80,154" marker-end="url(#arrowMuted)" />
          <text x="152" y="262" text-anchor="middle">重开</text>
          <path d="M530,222 C530,302 104,302 104,154" marker-end="url(#arrowMuted)" />
          <text x="330" y="296" text-anchor="middle">修改后重开</text>
        </g>
        <g v-for="s in prStates" :key="s.key" class="pr-node" :class="{ selected: prSelected === s.key }"
           @click="prSelected = s.key">
          <rect :x="s.x - 58" :y="s.y - 22" width="116" height="44" rx="12"
                :fill="s.bg" :stroke="s.color" :stroke-width="prSelected === s.key ? 2 : 1" />
          <text :x="s.x" :y="s.y - 2" text-anchor="middle" class="pr-name mono" :fill="s.color">{{ s.key }}</text>
          <text :x="s.x" :y="s.y + 14" text-anchor="middle" class="pr-cn">{{ s.cn }}</text>
        </g>
      </svg>
      <Transition name="stepfade" mode="out-in">
        <div :key="prSelected" class="pr-panel">
          <div class="flex">
            <el-tag :color="prInfo.bg" :style="{ color: prInfo.color, borderColor: prInfo.color }" effect="dark">{{ prSelected }}</el-tag>
            <b>{{ prInfo.cn }}</b>
          </div>
          <p class="step-talk">{{ prInfo.desc }}</p>
          <div class="muted">{{ prInfo.next }}</div>
        </div>
      </Transition>
    </section>

    <!-- 术语速查 -->
    <section id="terms" class="card">
      <div class="sec-head">
        <h2>术语速查：一句大白话</h2>
        <span class="muted">忘了哪个词，回来扫一眼</span>
      </div>
      <div class="term-grid">
        <div v-for="t in terms" :key="t.en" class="term-card">
          <div class="term-name">{{ t.zh }} <span class="mono term-en">{{ t.en }}</span></div>
          <div class="muted">{{ t.brief }}</div>
        </div>
      </div>
    </section>

    <!-- 角色 -->
    <section id="roles" class="card">
      <div class="sec-head">
        <h2>我在仓库里能干什么？</h2>
        <span class="muted">四种角色，权限从小到大</span>
      </div>
      <div class="role-grid">
        <div v-for="r in roles" :key="r.key" class="role-card" :style="{ '--rc': r.color }">
          <div class="role-key mono">{{ r.key }}</div>
          <div class="role-zh">{{ r.zh }}</div>
          <ul>
            <li v-for="p in r.can" :key="p">{{ p }}</li>
          </ul>
        </div>
      </div>
      <div class="muted" style="margin-top:10px">私有仓库对没有权限的人直接「隐身」（返回 404），不用担心代码被外人看到。</div>
    </section>

    <div class="guide-cta">
      <div>
        <b>看懂了？动手试试。</b>
        <div class="muted">建一个仓库，把上面的流程走一遍，10 分钟就能上手。</div>
      </div>
      <router-link to="/repos/new"><el-button type="primary" size="large">创建我的第一个仓库</el-button></router-link>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'

/* ---------- 交互式提交图 ---------- */
const step = ref(0)
const playing = ref(false)
let timer = null

const nodes = [
  { id: 'c1', x: 80, y: 170, lane: 'master', at: 0 },
  { id: 'c2', x: 170, y: 170, lane: 'master', at: 1 },
  { id: 'c3', x: 260, y: 170, lane: 'master', at: 2 },
  { id: 'f1', x: 350, y: 80, lane: 'feature', at: 4 },
  { id: 'f2', x: 440, y: 80, lane: 'feature', at: 5 },
  { id: 'c4', x: 350, y: 170, lane: 'master', at: 6 },
  { id: 'M', x: 540, y: 170, lane: 'merge', at: 9 }
]
const edges = [
  { id: 'e1', d: 'M80,170 L170,170', lane: 'master', at: 1 },
  { id: 'e2', d: 'M170,170 L260,170', lane: 'master', at: 2 },
  { id: 'e3', d: 'M260,170 C305,170 305,80 350,80', lane: 'feature', at: 4 },
  { id: 'e4', d: 'M350,80 L440,80', lane: 'feature', at: 5 },
  { id: 'e5', d: 'M260,170 L350,170', lane: 'master', at: 6 },
  { id: 'e6', d: 'M350,170 L540,170', lane: 'master', at: 9 },
  { id: 'e7', d: 'M440,80 C495,80 485,170 540,170', lane: 'feature', at: 9 }
]

const steps = [
  {
    title: '仓库诞生',
    talk: '仓库 = 项目文件夹 + 一本「历史账本」。在 CodeHub 建仓时，服务器会自动写入第一个提交 c1（一个 README 文件）。图上每个圆点，都是账本里的一次存档。',
    ui: '右上角「新建仓库」→ 填名字 → 创建，服务器自动完成初始化'
  },
  {
    title: '提交 = 游戏存档',
    talk: '每次 git commit，就往账本里记一笔：谁、什么时候、改了什么。存档随时可以回看、对比，甚至回退——所以放心大胆地改。',
    cmd: 'git add .\ngit commit -m "描述这次改了什么"'
  },
  {
    title: '历史串成链',
    talk: '提交一个接一个，串成一条链，这就是项目的完整历史。平台「提交」页看到的就是这条链，点任意一个都能看当时改动的细节。',
    cmd: 'git log --oneline'
  },
  {
    title: '开一个分支',
    talk: '分支 = 平行宇宙。想加新功能又怕改坏主线？从 c3 拉一条 feature 分支出去随便折腾，master 主线完全不受影响。此刻 feature 和 master 都指向 c3。',
    cmd: 'git checkout -b feature/login'
  },
  {
    title: '在分支上提交',
    talk: 'f1 落在上面那条新线上。注意：master 还停在 c3，一动不动——你的实验被隔离在自己的宇宙里。',
    cmd: 'git commit -m "feat: 新增登录页"'
  },
  {
    title: '推送到服务器',
    talk: 'git push 把本地的新存档上传到 CodeHub，队友才能看到你的分支。再提交一个 f2 并推上去，功能做完了。',
    cmd: 'git push -u origin feature/login'
  },
  {
    title: '主线也在前进',
    talk: '与此同时，队友在 master 上提交了 c4。两条线并行推进、互不干扰——这就是分支的意义：各干各的，最后再汇合。',
    cmd: '# 队友在他电脑上\ngit push origin master'
  },
  {
    title: '发起 PR（合并请求）',
    talk: 'PR = 交作业申请：「我 feature 上的改动做完了，请大家审一审，没问题就合进 master」。平台会自动算出两条线的差异（Diff）供评审。',
    ui: '仓库页 →「PR」标签 → 发起 PR → 源分支选 feature/login，目标选 master'
  },
  {
    title: '评审与行级评论',
    talk: '队友打开 Diff：红色行是被删的，绿色行是新增的。点行号就能在那一行上留言讨论。有人参与后，PR 自动从「待评审 OPEN」进入「评审中 REVIEWING」。',
    ui: 'PR 详情页 → Diff 标签 → 点某行左侧行号 → 写评论；评审人给出「通过」或「拒绝」'
  },
  {
    title: '合并，两条线汇合',
    talk: '审核通过后点「合并」：服务器做三方合并，生成合并提交 M，feature 的改动正式进入 master。如果两边改了同一行则会冲突，平台会拒绝合并（409），看下一节的解决办法。',
    ui: 'PR 详情页 → 审核通过（APPROVED）→ 点「合并」→ 状态变为 MERGED'
  }
]

const masterHeadX = computed(() => {
  const s = step.value
  if (s === 0) return 80
  if (s === 1) return 170
  if (s <= 5) return 260
  if (s <= 8) return 350
  return 540
})
const featureHeadX = computed(() => {
  const s = step.value
  if (s < 3) return 0
  if (s === 3) return 260
  if (s === 4) return 350
  return 440
})
const prPhase = computed(() => step.value >= 9 ? 'merged' : step.value === 8 ? 'review' : 'open')
const prLabel = computed(() => ({ open: 'PR · 待评审', review: 'PR · 评审中', merged: 'PR · 已合并' }[prPhase.value]))

function goto(i) {
  step.value = Math.max(0, Math.min(steps.length - 1, i))
  if (step.value === steps.length - 1) playing.value = false
}

watch(playing, on => {
  clearInterval(timer)
  if (on) {
    if (step.value === steps.length - 1) step.value = 0
    timer = setInterval(() => {
      if (step.value < steps.length - 1) step.value++
      else playing.value = false
    }, 3200)
  }
})
onBeforeUnmount(() => clearInterval(timer))

/* ---------- PR 状态机 ---------- */
const prSelected = ref('OPEN')
const prStates = [
  { key: 'OPEN', cn: '待评审', x: 92, y: 130, color: '#5eead4', bg: 'rgba(43,184,168,.12)',
    desc: 'PR 刚创建时的状态。任何有权限的成员都可以看 Diff、发评论；作者或管理员也可以直接关闭它。',
    next: '下一步：他人首次评论/审核 → REVIEWING；作者或管理员关闭 → CLOSED' },
  { key: 'REVIEWING', cn: '评审中', x: 300, y: 130, color: '#fbbf24', bg: 'rgba(251,191,36,.12)',
    desc: '有其他人参与评论或审核后自动进入。评审人在这里给出结论：通过（APPROVED）或拒绝（REJECTED），全程在时间线留痕。',
    next: '下一步：通过并合并 → MERGED；审核拒绝 → REJECTED；关闭 → CLOSED' },
  { key: 'MERGED', cn: '已合并', x: 530, y: 62, color: '#3fb950', bg: 'rgba(63,185,80,.12)',
    desc: '终点站。服务器完成三方合并并生成合并提交，改动正式进入目标分支。已合并的 PR 不能再关闭或重开，Diff 会展示合并提交的实际变更。',
    next: '终态：改动已进入目标分支，流程结束' },
  { key: 'REJECTED', cn: '审核被拒', x: 530, y: 200, color: '#f85149', bg: 'rgba(248,81,73,.12)',
    desc: '评审人认为改动还不行（有问题、方向不对等），给出拒绝结论。改动不会被合并，但讨论记录都还在。',
    next: '下一步：作者修改代码后「重开」→ 回到 OPEN 重新走流程' },
  { key: 'CLOSED', cn: '已关闭', x: 300, y: 252, color: '#9ca1ac', bg: 'rgba(156,161,172,.12)',
    desc: '作者或管理员主动放弃这个 PR（不做了、换个方案等）。关闭不等于删除，所有评论和记录仍可查看。',
    next: '下一步：反悔了？「重开」→ 回到 OPEN' }
]
const prInfo = computed(() => prStates.find(s => s.key === prSelected.value))

/* ---------- 操作指引 ---------- */
const workflow = [
  { title: '在平台建一个仓库', desc: '勾选初始化 README，服务器会帮你完成 Git 仓库的创建和第一次提交。',
    link: '/repos/new', linkText: '去建仓' },
  { title: '把仓库克隆到自己电脑', desc: 'clone = 第一次把服务器上的仓库完整下载下来。地址在仓库页顶部可以一键复制（下面是示例）。',
    cmd: 'git clone http://localhost:5173/git/你的用户名/仓库名.git\ncd 仓库名' },
  { title: '开分支，改代码', desc: '永远不要直接在 master 上改。开一条自己的分支，然后用编辑器随便改文件。',
    cmd: 'git checkout -b feature/my-feature' },
  { title: '提交并推送', desc: 'commit 是本地存档，push 才是上传到服务器。推送账号就是你的平台账号密码。',
    cmd: 'git add .\ngit commit -m "feat: 我的新功能"\ngit push -u origin feature/my-feature' },
  { title: '发起 PR', desc: '进入仓库的 PR 标签页发起合并请求：源分支选你的分支，目标选 master，页面会实时预览变更。',
    link: '/', linkText: '去工作台找仓库' },
  { title: '让队友评审', desc: '队友在 Diff 上逐行评论、提出修改意见；你按意见改完再 commit + push，PR 会自动更新。',
    cmd: '# 按评审意见修改后\ngit add .\ngit commit -m "fix: 按评审意见修改"\ngit push' },
  { title: '审核通过，合并', desc: '评审人给出「通过」，有权限的人点合并。遇到冲突（409）就按上面「冲突」一节的四步处理。',
    link: '/', linkText: '去看演示 PR' },
  { title: '同步最新主线', desc: '合并完成后，把最新的 master 拉回本地，开始下一轮开发。',
    cmd: 'git checkout master\ngit pull origin master' }
]

/* ---------- 术语 ---------- */
const terms = [
  { zh: '仓库', en: 'Repository', brief: '项目文件夹 + 完整历史账本' },
  { zh: '提交', en: 'Commit', brief: '一次「游戏存档」，记录谁改了什么' },
  { zh: '分支', en: 'Branch', brief: '平行宇宙，随便折腾不影响主线' },
  { zh: '主线', en: 'master', brief: '大家认可的正式版本所在的分支' },
  { zh: '克隆', en: 'clone', brief: '第一次把服务器仓库下载到本地' },
  { zh: '推送', en: 'push', brief: '把本地的新存档上传到服务器' },
  { zh: '拉取', en: 'pull', brief: '把别人的新提交同步回自己电脑' },
  { zh: '差异', en: 'Diff', brief: '红色删、绿色加，改动一目了然' },
  { zh: '合并请求', en: 'Pull Request', brief: '交作业申请：请审核并合入主线' },
  { zh: '合并', en: 'Merge', brief: '把两条线的改动汇成一条' },
  { zh: '冲突', en: 'Conflict', brief: '两人改同一行，需要人来拍板' },
  { zh: '裸仓库', en: 'Bare Repo', brief: '服务器端只存账本不存工作区的仓库' }
]

/* ---------- 角色 ---------- */
const roles = [
  { key: 'GUEST', zh: '访客', color: '#9ca1ac', can: ['浏览代码 / 提交历史', '克隆仓库到本地', '查看 PR 与 Issue'] },
  { key: 'DEVELOPER', zh: '开发者', color: '#5eead4', can: ['推送代码 / 建分支', '发起 PR、参与评论', '创建与评论 Issue'] },
  { key: 'ADMIN', zh: '管理员', color: '#79c0ff', can: ['开发者的一切权限', '管理仓库成员', '管理分支与 PR'] },
  { key: 'OWNER', zh: '拥有者', color: '#fbbf24', can: ['管理员的一切权限', '仓库设置与删除', '转让 / 完全控制'] }
]

/* ---------- 工具 ---------- */
async function copy(text) {
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制到剪贴板')
  } catch {
    ElMessage.warning('复制失败，请手动选择文本复制')
  }
}
</script>

<style scoped>
.guide { max-width: 980px; }
section { scroll-margin-top: 70px; }

/* Hero */
.guide-hero { position: relative; padding: 44px 8px 30px; overflow: hidden; }
.hero-glow {
  position: absolute; top: -120px; left: 50%; transform: translateX(-50%);
  width: 640px; height: 320px; pointer-events: none;
  background: radial-gradient(ellipse at center, rgba(var(--primary-rgb), .20), rgba(var(--primary-bright-rgb), .06) 55%, transparent 75%);
}
.hero-kicker { position: relative; color: var(--accent); font-size: var(--text-xs); letter-spacing: 3px; margin-bottom: 12px; }
.guide-hero h1 { position: relative; margin: 0 0 14px; font-size: var(--text-4xl); line-height: 1.25; letter-spacing: .5px; }
.grad-text { background: var(--gradient); -webkit-background-clip: text; background-clip: text; color: transparent; }
.hero-sub { position: relative; color: var(--muted); font-size: var(--text-base); line-height: 1.9; max-width: 640px; margin: 0 0 20px; }
.hero-chips { position: relative; display: flex; flex-wrap: wrap; gap: 10px; }
.chip {
  padding: 7px 14px; border: 1px solid var(--border-bright); border-radius: var(--radius-full);
  color: var(--text); font-size: var(--text-sm); background: var(--card);
  transition: border-color 150ms ease, color 150ms ease, transform 160ms var(--ease-out), background-color 150ms ease;
}
@media (hover: hover) and (pointer: fine) {
  .chip:hover { border-color: var(--primary); color: var(--primary-bright); background: var(--card-hover); transform: translateY(-1px); }
}

.sec-head { display: flex; align-items: baseline; gap: 12px; flex-wrap: wrap; margin-bottom: 16px; }
.sec-head h2 { margin: 0; font-size: 18px; }

/* 提交图动画 */
.demo-card { padding-bottom: 12px; }
.git-svg { width: 100%; display: block; background: var(--code-bg); border: 1px solid var(--border); border-radius: var(--radius-lg); }
.lane-label { fill: var(--muted); font-size: 11px; font-family: var(--font-mono); }

.edge {
  fill: none; stroke-width: 2.5; stroke-dasharray: 1; stroke-dashoffset: 1;
  transition: stroke-dashoffset .6s ease .1s;
}
.edge.on { stroke-dashoffset: 0; }
.edge.master { stroke: var(--primary); }
.edge.feature { stroke: var(--info); }

.gnode { opacity: 0; transform: scale(.3); transform-box: fill-box; transform-origin: center; transition: opacity 220ms ease, transform 260ms var(--ease-out); }
.gnode.on { opacity: 1; transform: scale(1); }
.gdot { stroke: var(--code-bg); stroke-width: 3; }
.gnode.master .gdot { fill: var(--primary-bright); }
.gnode.feature .gdot { fill: var(--info); }
.gnode.merge .gdot { fill: url(#mergeGrad); }
.gtext { fill: var(--bg); font-size: 10px; font-weight: 700; font-family: var(--font-mono); }
.merge-halo { fill: none; stroke: var(--primary-bright); stroke-width: 1.5; opacity: .5; animation: halo 2s ease-in-out infinite; }
@keyframes halo { 0%, 100% { opacity: .15; } 50% { opacity: .6; } }

.branch-hint { stroke: var(--primary-bright); stroke-width: 1.5; stroke-dasharray: 4 4; opacity: 0; transition: opacity .4s ease; }
.branch-hint.on { opacity: .7; }

.branch-pill { transition: transform 500ms var(--ease-out); }
.branch-pill rect { stroke-width: 1; }
.branch-pill text { font-size: 11px; font-family: var(--font-mono); font-weight: 600; }
.master-pill rect { fill: rgba(var(--primary-rgb), .16); stroke: var(--primary); }
.master-pill text { fill: var(--primary-bright); }
.feature-pill rect { fill: rgba(var(--info-rgb), .14); stroke: var(--info); }
.feature-pill text { fill: var(--info); }

.pr-arrow { fill: none; stroke: var(--primary-bright); stroke-width: 2; stroke-dasharray: 6 5; opacity: 0; transition: opacity .5s ease; }
.pr-arrow.on { opacity: .9; }
.pr-pill { opacity: 0; transition: opacity .5s ease; }
.pr-pill.on { opacity: 1; }
.pr-pill rect { stroke-width: 1; transition: fill .4s ease, stroke .4s ease; }
.pr-pill text { font-size: 11px; font-weight: 600; transition: fill .4s ease; }
.pr-pill.open rect { fill: rgba(var(--primary-rgb), .14); stroke: var(--primary); }
.pr-pill.open text { fill: var(--primary-bright); }
.pr-pill.review rect { fill: rgba(var(--warning-rgb), .14); stroke: var(--warning); }
.pr-pill.review text { fill: var(--warning); }
.pr-pill.merged rect { fill: rgba(var(--success-rgb), .14); stroke: var(--success-bright); }
.pr-pill.merged text { fill: var(--success-bright); }
.review-bubble { opacity: 0; transition: opacity .4s ease; }
.review-bubble.on { opacity: 1; }
.review-bubble rect, .review-bubble path { fill: rgba(var(--warning-rgb), .12); stroke: var(--warning); stroke-width: 1; }
.review-bubble text { fill: var(--warning); font-size: 11px; }

.demo-controls { display: flex; align-items: center; gap: 12px; margin: 14px 0; flex-wrap: wrap; }
.dots { display: flex; gap: 7px; flex: 1; justify-content: center; }
.dot { width: 9px; height: 9px; border-radius: var(--radius-full); background: var(--border-bright); cursor: pointer; transition: background-color 150ms ease, transform 160ms var(--ease-out); }
.dot.done { background: var(--primary); }
.dot.active { background: var(--primary-bright); transform: scale(1.35); box-shadow: 0 0 0 3px rgba(var(--primary-rgb), .18); }

.step-panel { background: var(--bg-soft); border: 1px solid var(--border); border-radius: var(--radius-lg); padding: 16px 18px; min-height: 150px; }
.step-title { display: flex; align-items: center; gap: 10px; font-size: 15px; }
.step-no { color: var(--accent); font-size: 12px; }
.step-talk { color: var(--text-soft); font-size: var(--text-sm); line-height: 1.9; margin: 10px 0 12px; }
.stepfade-enter-active, .stepfade-leave-active { transition: opacity 180ms ease, transform 180ms var(--ease-out); }
.stepfade-enter-from { opacity: 0; transform: translateY(6px); }
.stepfade-leave-to { opacity: 0; transform: translateY(-6px); }

.cmd-block { position: relative; background: var(--code-bg); border: 1px solid var(--border); border-radius: var(--radius-md); padding: 12px 14px; }
.cmd-block pre { margin: 0; font-size: 12.5px; line-height: 1.8; color: var(--code-fg); white-space: pre-wrap; word-break: break-all; }
.cmd-tag { position: absolute; top: -9px; left: 12px; background: var(--card); padding: 0 8px; font-size: 11px; color: var(--muted); border: 1px solid var(--border); border-radius: var(--radius-sm); }
.cmd-tag.ui { color: var(--accent); }
.copy-btn { position: absolute; top: 8px; right: 8px; }
.ui-block { position: relative; background: rgba(var(--primary-rgb), .06); border: 1px dashed rgba(var(--primary-bright-rgb), .35); border-radius: var(--radius-md); padding: 12px 14px; font-size: 13px; color: var(--text-soft); }

/* 冲突 */
.conflict-diagram { max-width: 560px; margin: 0 auto; text-align: center; }
.cfile { border: 1px solid var(--border); border-radius: var(--radius-md); overflow: hidden; text-align: left; background: var(--code-bg); }
.cfile-head { padding: 7px 12px; font-size: 11.5px; color: var(--muted); background: var(--bg-soft); border-bottom: 1px solid var(--border); }
.cfile pre { margin: 0; padding: 10px 14px; font-size: 13px; color: var(--text-soft); }
.cfile-pair { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
.cfile.mine { border-color: rgba(var(--primary-bright-rgb), .45); }
.cfile.mine b { color: var(--primary-bright); }
.cfile.theirs { border-color: rgba(var(--info-rgb), .45); }
.cfile.theirs b { color: var(--info); }
.cfile.result { border-color: rgba(var(--danger-rgb), .55); }
.cfile.result .cfile-head { color: var(--danger-soft); }
.cfile.result pre { color: var(--danger-soft); }
.cfile-arrow { color: var(--muted); font-size: 18px; padding: 6px 0; }
.conflict-fix { margin-top: 18px; font-size: var(--text-sm); line-height: 2.1; color: var(--text-soft); }
.fix-step { display: inline-flex; align-items: center; gap: 6px; margin-right: 14px; }
.fix-step i { font-style: normal; width: 18px; height: 18px; border-radius: var(--radius-full); background: rgba(var(--primary-rgb), .18); color: var(--primary-bright); font-size: 11px; display: inline-flex; align-items: center; justify-content: center; }
.fix-step code { background: var(--code-bg); border: 1px solid var(--border); padding: 1px 7px; border-radius: var(--radius-xs); font-size: 12px; color: var(--code-fg); }

/* 操作流程 */
.flow-step { display: flex; gap: 16px; }
.flow-rail { display: flex; flex-direction: column; align-items: center; width: 30px; flex-shrink: 0; }
.flow-no {
  width: 28px; height: 28px; border-radius: var(--radius-full); flex-shrink: 0;
  background: rgba(var(--primary-rgb), .14); border: 1px solid var(--primary); color: var(--primary-bright);
  display: flex; align-items: center; justify-content: center; font-size: 13px; font-weight: 700;
}
.flow-line { width: 2px; flex: 1; background: linear-gradient(var(--primary), rgba(var(--primary-bright-rgb), .25)); margin: 4px 0; }
.flow-body { flex: 1; padding-bottom: 22px; min-width: 0; }
.flow-title { display: flex; align-items: center; gap: 12px; font-size: 15px; }
.flow-link { font-size: 12.5px; }
.flow-desc { margin: 6px 0 10px; line-height: 1.8; }

/* PR 状态机 */
.pr-svg { width: 100%; display: block; background: var(--code-bg); border: 1px solid var(--border); border-radius: var(--radius-lg); }
.arrow-muted { fill: var(--muted); }
.pr-edges path { fill: none; stroke: var(--border-bright); stroke-width: 1.5; }
.pr-edges text { fill: var(--muted); font-size: 11px; }
.pr-node { cursor: pointer; }
.pr-node rect { transition: stroke-width 150ms ease; }
.pr-node:hover rect { stroke-width: 2; }
.pr-name { font-size: 13px; font-weight: 700; }
.pr-cn { fill: var(--muted); font-size: 10.5px; }
.pr-panel { background: var(--bg-soft); border: 1px solid var(--border); border-radius: var(--radius-lg); padding: 14px 18px; margin-top: 14px; min-height: 110px; }
.pr-panel .el-tag { border: 1px solid; }

/* 术语 */
.term-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 10px; }
.term-card { background: var(--bg-soft); border: 1px solid var(--border); border-radius: var(--radius-md); padding: 12px 14px; transition: border-color 150ms ease; }
.term-card:hover { border-color: var(--border-bright); }
.term-name { font-weight: 600; font-size: 14px; margin-bottom: 4px; }
.term-en { color: var(--accent); font-size: 11.5px; font-weight: 400; margin-left: 4px; }

/* 角色 */
.role-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 12px; }
.role-card { background: var(--bg-soft); border: 1px solid var(--border); border-top: 3px solid var(--rc); border-radius: var(--radius-md); padding: 14px 16px; }
.role-key { color: var(--rc); font-weight: 700; font-size: 14px; }
.role-zh { font-size: 13px; color: var(--text); margin: 2px 0 8px; }
.role-card ul { margin: 0; padding-left: 16px; color: var(--muted); font-size: 12.5px; line-height: 2; }

/* CTA */
.guide-cta {
  display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap;
  border: 1px solid transparent; border-radius: var(--radius); padding: 22px 24px; margin-top: 20px;
  background: var(--card) padding-box, var(--gradient) border-box;
}
.guide-cta b { font-size: 16px; }
.guide-cta .muted { margin-top: 4px; }

@media (max-width: 720px) {
  .guide-hero h1 { font-size: var(--text-3xl); }
  .cfile-pair { grid-template-columns: 1fr; }
}
@media (prefers-reduced-motion: reduce) {
  .edge, .gnode, .branch-pill, .branch-hint, .pr-arrow, .pr-pill, .review-bubble, .dot { transition: none; }
  .merge-halo, .dot.active { animation: none; }
  .chip:hover { transform: none; }
}
</style>