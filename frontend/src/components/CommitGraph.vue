<template>
  <div class="cg-shell" ref="shellRef" v-loading="loading" element-loading-background="rgba(5,7,15,.6)">
    <div class="cg-nebula"></div>
    <canvas class="cg-sky" ref="canvasRef"></canvas>

    <div class="cg-legend" v-if="commits.length">
      <span v-for="b in branches" :key="b.name" class="lg-branch" @click="onRefClick(b)" :title="'浏览 ' + b.name">
        <i class="lg-dot" :style="{ background: colorOfSha[b.sha] || '#22d3ee', boxShadow: '0 0 6px ' + (colorOfSha[b.sha] || '#22d3ee') }"></i>
        {{ b.name }}
        <em v-if="b.isDefault">默认</em>
      </span>
      <span class="lg-tag" v-if="tags.length">✦ {{ tags.length }} 个标签</span>
      <div class="spacer"></div>
      <span class="lg-count">{{ commits.length }} 个提交<template v-if="truncated">（仅最近 {{ commits.length }} 条）</template></span>
      <span class="lg-time">时间 →</span>
    </div>

    <div class="cg-scroll" ref="scrollRef" v-if="commits.length" :class="{ dragging: isDragging }"
         tabindex="0" role="region" aria-label="提交图谱，可用方向键滚动，或按住鼠标拖动平移"
         @pointerdown="onPointerDown" @pointermove="onPointerMove" @pointerup="onPointerUp" @pointercancel="onPointerUp">
      <div class="cg-body" :style="{ width: graph.width + 'px', height: graph.height + 'px' }">
        <svg class="cg-svg" :width="graph.width" :height="graph.height">
          <defs>
            <radialGradient v-for="(c, k) in PALETTE" :key="k" :id="'cgG' + k">
              <stop offset="0%" stop-color="#ffffff" stop-opacity=".95" />
              <stop offset="30%" :stop-color="c" stop-opacity=".5" />
              <stop offset="100%" :stop-color="c" stop-opacity="0" />
            </radialGradient>
            <radialGradient id="cgGold">
              <stop offset="0%" stop-color="#fffbeb" stop-opacity="1" />
              <stop offset="30%" stop-color="#fbbf24" stop-opacity=".6" />
              <stop offset="100%" stop-color="#f59e0b" stop-opacity="0" />
            </radialGradient>
            <filter id="cgSoft" x="-30%" y="-30%" width="160%" height="160%">
              <feGaussianBlur stdDeviation="3.5" />
            </filter>
            <filter id="cgNeb" x="-60%" y="-60%" width="220%" height="220%">
              <feTurbulence type="fractalNoise" baseFrequency="0.12" numOctaves="3" seed="7" result="n" />
              <feDisplacementMap in="SourceGraphic" in2="n" scale="7" />
            </filter>
            <marker id="cgArrO" viewBox="0 0 8 8" refX="6.5" refY="4" markerWidth="6.5" markerHeight="6.5" orient="auto">
              <path d="M0,0.6 L7.4,4 L0,7.4 Z" fill="#6366f1" />
            </marker>
            <marker id="cgArrR" viewBox="0 0 8 8" refX="6.5" refY="4" markerWidth="6.5" markerHeight="6.5" orient="auto">
              <path d="M0,0.6 L7.4,4 L0,7.4 Z" fill="#fbbf24" />
            </marker>
          </defs>

          <!-- 能量光流：主线亮、分支暗 -->
          <g filter="url(#cgSoft)">
            <path v-for="(p, i) in graph.paths" :key="'a' + i" :d="p.d" fill="none"
                  :stroke="p.color" :stroke-width="p.main ? 9 : 6" stroke-linecap="round"
                  :opacity="p.stub ? 0.03 : (hoverSha && !isHot(p) ? 0.05 : (p.main ? 0.26 : 0.09))" />
          </g>
          <g>
            <path v-for="(p, i) in graph.paths" :key="'l' + i" :id="'cgE' + i" :d="p.d" fill="none"
                  :stroke="p.color" :stroke-width="p.main ? 1.2 : 1" stroke-linecap="round"
                  :stroke-dasharray="p.stub ? '3 6' : null"
                  :opacity="p.stub ? 0.3 : (hoverSha && !isHot(p) ? 0.1 : (p.main ? 0.35 : 0.16))" />
          </g>
          <g>
            <template v-for="(p, i) in graph.paths">
              <template v-if="!p.stub">
                <path v-for="(s, k) in activeStrands" :key="i + 's' + k" :d="strandD(p, s)" fill="none"
                      pathLength="100" :stroke="s.white ? '#ffffff' : (s.light ? lighten(p.color, s.light) : p.color)"
                      :stroke-width="s.w + (p.main ? 0.3 : 0)" stroke-linecap="round" :stroke-dasharray="s.dash"
                      class="cg-strand"
                      :style="{ animationDuration: s.dur + 's', animationDelay: (p.delay * s.dur / 2.4) + 's' }"
                      :opacity="hoverSha && !isHot(p) ? 0.12 : s.op * (p.main ? 1 : 0.55)" />
              </template>
            </template>
          </g>
          <g v-if="rich">
            <template v-for="(p, i) in graph.paths">
              <circle v-if="!p.stub" :key="'k' + i" class="cg-spark" :r="p.main ? 1.9 : 1.3" fill="#ffffff"
                      :style="{ filter: 'drop-shadow(0 0 4px ' + p.color + ')' }"
                      :opacity="hoverSha && !isHot(p) ? 0.15 : (p.main ? 0.95 : 0.6)">
                <animateMotion :dur="(2.6 + (i % 3) * 0.5) + 's'" repeatCount="indefinite" :begin="p.delay + 's'">
                  <mpath :href="'#cgE' + i" />
                </animateMotion>
              </circle>
              <circle v-if="!p.stub && p.main" :key="'k2' + i" class="cg-spark" r="1.1" fill="#ffffff"
                      :style="{ filter: 'drop-shadow(0 0 3px ' + p.color + ')' }"
                      :opacity="hoverSha && !isHot(p) ? 0.1 : 0.7">
                <animateMotion :dur="(2.6 + (i % 3) * 0.5) + 's'" repeatCount="indefinite" :begin="(p.delay + 0.4) + 's'">
                  <mpath :href="'#cgE' + i" />
                </animateMotion>
              </circle>
            </template>
          </g>

          <!-- 恒星节点：白热核心 + 水平衍射芒 + 星云壳（主线最亮） -->
          <g v-for="n in graph.nodes" :key="n.sha" :transform="`translate(${n.x},${n.y})`"
             class="cg-node" @mouseenter="hoverSha = n.sha" @mouseleave="hoverSha = ''" @click="onNodeClick(n.sha)">
            <g class="cg-star-inner" :class="{ hot: hoverSha === n.sha }">
              <circle :r="n.L * 2.7" :fill="`url(#${n.tagged ? 'cgGold' : 'cgG' + n.ci})`" class="cg-corona"
                      :opacity="n.main || n.tier > 1 ? 1 : 0.6" />
              <g v-if="n.isHead || n.tagged" class="cg-nebshell" filter="url(#cgNeb)">
                <circle :r="n.tier === 3 ? 15 : 12" fill="none" :stroke="lighten(n.color, .45)" stroke-width="1.3" stroke-dasharray="7 3 11 4 6 5" opacity=".9" />
                <circle :r="n.tier === 3 ? 21 : 17" fill="none" :stroke="n.color" stroke-width="1" stroke-dasharray="4 8 13 5" opacity=".55" />
              </g>
              <circle v-if="n.isHead && n.tier < 3" class="cg-ring" r="12" fill="none" :stroke="n.color" stroke-width="1.2" />
              <circle v-if="n.isMerge" r="9" fill="none" :stroke="n.tagged ? '#fbbf24' : n.color" stroke-width="1" opacity=".5" />
              <g class="cg-spikes" :style="{ animationDelay: (n.i * 0.7 % 3) + 's' }">
                <path :d="spikeH(n.L)" :fill="n.tagged ? '#fde68a' : '#ffffff'" :opacity="n.tier === 1 ? 0.7 : 0.95" />
                <path v-if="n.tier > 1" :d="sparkle(n.L * 0.5)" :fill="n.tagged ? '#fbbf24' : '#ffffff'" opacity=".45" transform="rotate(45)" />
              </g>
              <circle :r="n.tier === 3 ? 3 : (n.tier === 2 ? 2.4 : 1.8)" fill="#ffffff" />
            </g>
            <g v-if="interactive && selIndex(n.sha) !== -1" class="cg-sel">
              <circle r="15" fill="#22d3ee" opacity=".07" />
              <circle r="15" fill="none" stroke="#22d3ee" stroke-width="1.6" opacity=".9" />
              <circle cx="13" cy="-13" r="7.5" fill="#0b3a4a" stroke="#22d3ee" stroke-width="1" />
              <text x="13" y="-13" text-anchor="middle" dominant-baseline="central" fill="#d9fbff" font-size="9.5" font-weight="700">{{ selIndex(n.sha) + 1 }}</text>
            </g>
            <circle r="18" fill="transparent" />
          </g>

          <!-- PR 评审连线：源分支头 → 目标分支头 -->
          <g v-if="prPaths.length" class="cg-prlayer">
            <template v-for="l in prPaths" :key="'pr' + l.id">
              <path :d="l.d" fill="none" :stroke="l.color" stroke-width="5" opacity=".1" filter="url(#cgSoft)" />
              <path :d="l.d" fill="none" :stroke="l.color" stroke-width="1.5" stroke-dasharray="6 5"
                    class="cg-prline" :marker-end="l.status === 'REVIEWING' ? 'url(#cgArrR)' : 'url(#cgArrO)'" opacity=".85" />
            </template>
          </g>
        </svg>

        <!-- PR 连线徽章（弧线中点，点击进 PR 详情） -->
        <div v-for="l in prPaths" :key="'pc' + l.id" class="cg-prchip"
             :style="{ left: l.mx + 'px', top: l.my + 'px', '--c': l.color }"
             :title="l.title + '（' + l.sourceBranch + ' → ' + l.targetBranch + '）'"
             @click.stop="goPr(l)">PR #{{ l.number }}</div>

        <!-- 分支/标签徽章（星上方） -->
        <div v-for="n in graph.nodes" :key="'c' + n.sha" class="cg-chips"
             :style="{ left: (n.x - COL_W / 2 + 8) + 'px', top: (n.y - 46) + 'px', width: (COL_W - 16) + 'px' }">
          <span v-for="b in refsBySha[n.sha]?.branches || []" :key="'b' + b.name"
                class="cg-chip cg-chip-branch" :style="{ '--c': colorOfSha[b.sha] || n.color }"
                @click.stop="onRefClick(b)">{{ b.name }}</span>
          <span v-for="t in refsBySha[n.sha]?.tags || []" :key="'t' + t.name"
                class="cg-chip cg-chip-tag" :title="t.message || t.name">✦ {{ t.name }}</span>
        </div>

        <!-- 提交信息（星下方） -->
        <div v-for="n in graph.nodes" :key="'m' + n.sha" class="cg-label" :class="{ hot: hoverSha === n.sha }"
             :style="{ left: (n.x - COL_W / 2 + 8) + 'px', top: (n.y + 26) + 'px', width: (COL_W - 16) + 'px' }"
             @mouseenter="hoverSha = n.sha" @mouseleave="hoverSha = ''" @click="onNodeClick(n.sha)">
          <div class="cg-msg" :title="n.message">{{ n.shortMessage }}</div>
          <div class="cg-meta mono">{{ n.shortSha }} · {{ relTime(n.time) }}</div>
          <div class="cg-author">{{ n.authorName }}<template v-if="n.isMerge"> · 合并</template></div>
        </div>
      </div>
    </div>

    <!-- 底部提交详情条：悬停恒星时显示，不遮挡星图 -->
    <div class="cg-detail" v-if="commits.length">
      <template v-if="hoverNode">
        <span class="detail-sha mono">{{ hoverNode.shortSha }}</span>
        <span class="detail-msg" :title="hoverNode.message">{{ hoverNode.message }}</span>
        <span class="detail-meta">{{ hoverNode.authorName }} · {{ fmtTime(hoverNode.time) }}</span>
        <span class="detail-meta mono" v-if="hoverNode.parentShas.length > 1">
          父提交 {{ hoverNode.parentShas.map(s => s.slice(0, 7)).join(' + ') }}
        </span>
      </template>
      <span v-else class="detail-hint">{{ interactive ? '单击恒星选中查看详情 · 选中两颗可对比或发起 PR · 按住鼠标拖动平移画布' : '悬停恒星查看提交详情 · 按住鼠标拖动平移画布' }}</span>
    </div>

    <el-empty v-if="!loading && !commits.length" description="暂无提交" class="cg-empty" />
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import api from '../api'
import { startStarSky } from './starSky'

const props = defineProps({
  repoId: { type: Number, required: true },
  interactive: { type: Boolean, default: false },
  selectedShas: { type: Array, default: () => [] },
  prLinks: { type: Array, default: () => [] }
})
const emit = defineEmits(['select'])
const router = useRouter()

const loading = ref(false)
const commits = ref([])
const branches = ref([])
const tags = ref([])
const truncated = ref(false)
const hoverSha = ref('')
const scrollRef = ref(null)

const COL_W = 172
const LANE_H = 150
const PAD_X = 70
const PAD_Y = 84
const PALETTE = ['#38bdf8', '#fb923c', '#f472b6', '#34d399', '#a78bfa', '#fbbf24', '#22d3ee', '#fb7185', '#4ade80', '#818cf8']

/* 光丝束：白热芯 + 亮色丝 + 本色丝 + 暗丝，各股流速/相位/偏移不同 */
const STRANDS = [
  { off: 0, cf: 0, w: 1.5, dash: '26 74', dur: 2.2, op: .95, white: true },
  { off: 2.6, cf: .18, w: 2.2, dash: '18 8 4 70', dur: 2.9, op: .8, light: .55 },
  { off: -2.6, cf: -.14, w: 1.2, dash: '10 6 30 54', dur: 3.5, op: .7 },
  { off: 4.2, cf: .3, w: 1, dash: '4 12 20 64', dur: 4.2, op: .5, light: .25 }
]
function lighten(hex, f) {
  const n = parseInt(hex.slice(1), 16)
  const m = v => Math.round(v + (255 - v) * f)
  return `rgb(${m(n >> 16)},${m((n >> 8) & 255)},${m(n & 255)})`
}
function strandD(p, s) {
  const y1 = p.y1 + s.off, y2 = p.y2 + s.off * 0.25
  if (p.y1 === p.y2) return `M ${p.x1} ${y1} L ${p.x2} ${y2}`
  const c = p.c * (1 + s.cf)
  return `M ${p.x1} ${y1} C ${p.x1 + c} ${y1}, ${p.x2 - c} ${y2}, ${p.x2} ${y2}`
}

async function load() {
  loading.value = true
  try {
    const g = await api.get(`/repos/${props.repoId}/code/graph`, { params: { limit: 300 } })
    commits.value = g.commits
    branches.value = g.branches
    tags.value = g.tags
    truncated.value = g.truncated
    await nextTick()
    if (scrollRef.value) scrollRef.value.scrollLeft = scrollRef.value.scrollWidth
  } finally { loading.value = false }
}

/* ---------- 横向泳道布局：最旧在左，最新在右 ---------- */
const graph = computed(() => {
  const rows = commits.value
  const n = rows.length
  const idxBySha = new Map(rows.map((c, i) => [c.sha, i]))
  const lanes = []
  let colorSeq = 0
  const defBranch = branches.value.find(b => b.isDefault)
  const mainCi = defBranch && idxBySha.has(defBranch.sha) ? 0 : -1
  if (mainCi === 0) {
    lanes[0] = { sha: defBranch.sha, ci: 0 }
    colorSeq = 1
  }
  const alloc = sha => {
    let j = lanes.findIndex(l => !l)
    if (j === -1) j = lanes.length
    lanes[j] = { sha, ci: colorSeq++ % PALETTE.length }
    return j
  }
  const X = i => PAD_X + (n - 1 - i) * COL_W
  const Y = l => PAD_Y + l * LANE_H
  const nodes = []
  const edges = []
  rows.forEach((c, i) => {
    let lane = -1
    for (let l = 0; l < lanes.length; l++) {
      if (lanes[l] && lanes[l].sha === c.sha) {
        if (lane === -1) lane = l
        else lanes[l] = null
      }
    }
    if (lane === -1) lane = alloc(c.sha)
    const ci = lanes[lane].ci
    nodes.push({ ...c, i, lane, ci, color: PALETTE[ci], x: X(i), y: Y(lane) })
    const ps = c.parentShas || []
    if (ps.length === 0) lanes[lane] = null
    else lanes[lane] = { sha: ps[0], ci }
    ps.forEach((p, k) => {
      let tl
      if (k === 0) tl = lane
      else {
        tl = lanes.findIndex(l => l && l.sha === p)
        if (tl === -1) tl = alloc(p)
      }
      edges.push({ child: i, childSha: c.sha, parentSha: p, stubLane: tl, ci: k === 0 ? ci : lanes[tl].ci })
    })
  })
  const nodeBySha = new Map(nodes.map(nd => [nd.sha, nd]))
  let maxLane = 0
  nodes.forEach(nd => { maxLane = Math.max(maxLane, nd.lane) })
  edges.forEach(e => { maxLane = Math.max(maxLane, e.stubLane) })
  const paths = edges.map((e, k) => {
    const child = nodeBySha.get(e.childSha)
    const parent = nodeBySha.get(e.parentSha)
    const stub = !parent
    const x2 = child.x, y2 = child.y
    const x1 = stub ? x2 - COL_W * 0.55 : parent.x
    const y1 = stub ? Y(e.stubLane) : parent.y
    const c = y1 === y2 ? 0 : Math.min((x2 - x1) * 0.5, COL_W * 0.55)
    const d = y1 === y2
      ? `M ${x1} ${y1} L ${x2} ${y2}`
      : `M ${x1} ${y1} C ${x1 + c} ${y1}, ${x2 - c} ${y2}, ${x2} ${y2}`
    return { ...e, d, stub, x1, y1, x2, y2, c, main: e.ci === mainCi, color: PALETTE[e.ci], delay: -((k * 0.37) % 2.4) }
  })
  // 亮度三档：默认HEAD/标签 > 其他HEAD/合并 > 普通提交；主线整体更亮
  const tagSet = new Set(tags.value.map(t => t.sha))
  const headSet = new Set(branches.value.map(b => b.sha))
  nodes.forEach(nd => {
    nd.tagged = tagSet.has(nd.sha)
    nd.isHead = headSet.has(nd.sha)
    nd.isMerge = nd.parentShas.length > 1
    nd.main = nd.ci === mainCi
    nd.tier = (nd.isHead && nd.main) || nd.tagged ? 3 : (nd.isHead || nd.isMerge ? 2 : 1)
    nd.L = nd.tier === 3 ? 12 : (nd.tier === 2 ? 9 : 5.5)
  })
  return { nodes, paths, rich: paths.length <= 60, width: PAD_X * 2 + (n - 1) * COL_W, height: PAD_Y + maxLane * LANE_H + 96 }
})

const rich = computed(() => graph.value.rich)
const activeStrands = computed(() => rich.value ? STRANDS : STRANDS.slice(0, 2))

const refsBySha = computed(() => {
  const m = {}
  branches.value.forEach(b => { (m[b.sha] ||= { branches: [], tags: [] }).branches.push(b) })
  tags.value.forEach(t => { (m[t.sha] ||= { branches: [], tags: [] }).tags.push(t) })
  return m
})
const colorOfSha = computed(() => Object.fromEntries(graph.value.nodes.map(nd => [nd.sha, nd.color])))
const hoverNode = computed(() => graph.value.nodes.find(nd => nd.sha === hoverSha.value) || null)

/* 鼠标拖动平移画布 */
const isDragging = ref(false)
const drag = { active: false, moved: false, x: 0, y: 0, sl: 0, st: 0 }
function onPointerDown(e) {
  if (e.button !== 0 || !scrollRef.value) return
  drag.active = true
  drag.moved = false
  drag.x = e.clientX
  drag.y = e.clientY
  drag.sl = scrollRef.value.scrollLeft
  drag.st = scrollRef.value.scrollTop
  // 不立即捕获指针：捕获会把 click 重定向到容器，吞掉恒星/标签的点击；超过拖动阈值再捕获
}
function onPointerMove(e) {
  if (!drag.active || !scrollRef.value) return
  const dx = e.clientX - drag.x
  const dy = e.clientY - drag.y
  if (Math.abs(dx) + Math.abs(dy) > 4) {
    if (!drag.moved) scrollRef.value.setPointerCapture(e.pointerId)
    drag.moved = true
    isDragging.value = true
  }
  scrollRef.value.scrollLeft = drag.sl - dx
  scrollRef.value.scrollTop = drag.st - dy
}
function onPointerUp(e) {
  drag.active = false
  isDragging.value = false
  if (scrollRef.value?.hasPointerCapture(e.pointerId)) scrollRef.value.releasePointerCapture(e.pointerId)
}

function isHot(p) {
  return hoverSha.value && (p.childSha === hoverSha.value || p.parentSha === hoverSha.value)
}

function sparkle(L) {
  const a = L * 0.14
  return `M 0 ${-L} C ${a} ${-a}, ${a} ${-a}, ${L} 0 C ${a} ${a}, ${a} ${a}, 0 ${L} C ${-a} ${a}, ${-a} ${a}, ${-L} 0 C ${-a} ${-a}, ${-a} ${-a}, 0 ${-L} Z`
}

/* 水平衍射芒：细长横芒 + 短竖芒，参考真实恒星照片的十字星芒 */
function spikeH(L) {
  const H = L * 2.8, V = L * 0.9, a = L * 0.12
  return `M ${-H} 0 C ${-a} ${-a}, ${-a} ${-a}, 0 ${-V} C ${a} ${-a}, ${a} ${-a}, ${H} 0 C ${a} ${a}, ${a} ${a}, 0 ${V} C ${-a} ${a}, ${-a} ${a}, ${-H} 0 Z`
}

function relTime(t) {
  const diff = Date.now() - t
  const min = Math.floor(diff / 60000)
  if (min < 1) return '刚刚'
  if (min < 60) return `${min} 分钟前`
  const h = Math.floor(min / 60)
  if (h < 24) return `${h} 小时前`
  const d = Math.floor(h / 24)
  if (d < 30) return `${d} 天前`
  return new Date(t).toLocaleDateString('zh-CN')
}
function fmtTime(t) { return new Date(t).toLocaleString('zh-CN', { hour12: false }) }

function goCommit(sha) {
  if (drag.moved) return
  router.push(`/repo/${props.repoId}/commit/${sha}`)
}
function goRef(name) {
  if (drag.moved) return
  router.push(`/repo/${props.repoId}/code?ref=${encodeURIComponent(name)}`)
}

/* ---------- 工作台交互模式：点击选中而非跳转 ---------- */
function selIndex(sha) { return props.selectedShas.indexOf(sha) }
function onNodeClick(sha) {
  if (drag.moved) return
  if (props.interactive) emit('select', sha)
  else goCommit(sha)
}
function onRefClick(b) {
  if (drag.moved) return
  if (props.interactive) emit('select', b.sha)
  else goRef(b.name)
}
function goPr(l) {
  if (drag.moved) return
  router.push(`/repo/${props.repoId}/pr/${l.id}`)
}
/* PR 评审连线：源分支头 → 目标分支头，向上拱起的虚线弧 */
const prPaths = computed(() => {
  if (!props.prLinks.length) return []
  const bySha = new Map(graph.value.nodes.map(nd => [nd.sha, nd]))
  return props.prLinks.map(l => {
    const s = bySha.get(l.sourceSha), t = bySha.get(l.targetSha)
    if (!s || !t || s.sha === t.sha) return null
    const bow = Math.max(56, Math.abs(s.y - t.y) * 0.4 + 46)
    const sy = s.y - 16, ty = t.y - 16
    const d = `M ${s.x} ${sy} C ${s.x} ${sy - bow}, ${t.x} ${ty - bow}, ${t.x} ${ty}`
    const color = l.status === 'REVIEWING' ? '#fbbf24' : '#6366f1'
    return { ...l, d, color, mx: (s.x + t.x) / 2, my: (sy + ty) / 2 - bow * 0.75 }
  }).filter(Boolean)
})
defineExpose({ reload: load })

/* ---------- 星空背景（共用 starSky） ---------- */
const shellRef = ref(null)
const canvasRef = ref(null)
let stopSky = null

watch(() => props.repoId, load)
onMounted(() => { load(); stopSky = startStarSky(canvasRef.value, shellRef.value) })
onBeforeUnmount(() => stopSky?.())
</script>

<style scoped>
.cg-shell {
  position: relative; overflow: hidden; min-height: 380px;
  border: 1px solid #1c2436; border-radius: 12px; margin-bottom: 16px;
  background: linear-gradient(180deg, #05070f, #070b16 55%, #05070f);
  box-shadow: inset 0 0 80px rgba(10, 16, 34, .8), 0 1px 3px rgba(0, 0, 0, .4);
}
.cg-nebula {
  position: absolute; inset: 0; pointer-events: none;
  background:
    radial-gradient(ellipse 60% 45% at 18% 10%, rgba(99, 102, 241, .17), transparent 60%),
    radial-gradient(ellipse 50% 40% at 86% 28%, rgba(34, 211, 238, .10), transparent 60%),
    radial-gradient(ellipse 55% 50% at 60% 92%, rgba(168, 85, 247, .11), transparent 65%),
    radial-gradient(ellipse 40% 35% at 32% 58%, rgba(244, 114, 182, .06), transparent 60%);
}
.cg-sky { position: absolute; inset: 0; width: 100%; height: 100%; pointer-events: none; }

.cg-legend {
  position: relative; z-index: 2; display: flex; align-items: center; flex-wrap: wrap; gap: 6px 14px;
  padding: 10px 16px; border-bottom: 1px solid rgba(148, 163, 184, .12);
  background: rgba(7, 10, 20, .55); backdrop-filter: blur(6px);
  font-size: 12.5px;
}
.lg-branch { display: inline-flex; align-items: center; gap: 6px; color: #c9d4e3; cursor: pointer; font-family: Consolas, monospace; }
.lg-branch:hover { color: #fff; }
.lg-branch em { font-style: normal; font-size: 10.5px; color: #34d399; border: 1px solid rgba(52, 211, 153, .4); border-radius: 4px; padding: 0 4px; }
.lg-dot { width: 8px; height: 8px; border-radius: 50%; }
.lg-tag { color: #fbbf24; text-shadow: 0 0 8px rgba(251, 191, 36, .5); }
.lg-count { color: #8b949e; font-size: 12px; }
.lg-time { color: #5b6572; font-size: 11.5px; letter-spacing: 1px; }

.cg-scroll { position: relative; z-index: 1; overflow: auto; max-height: 72vh; cursor: grab; }
.cg-scroll.dragging { cursor: grabbing; }
.cg-body { position: relative; user-select: none; -webkit-user-select: none; }
.cg-svg { position: absolute; left: 0; top: 0; }

/* 能量光丝：亮段沿曲线从旧提交流向新提交 */
.cg-strand { animation: cgpulse 2.4s linear infinite; }
@keyframes cgpulse { from { stroke-dashoffset: 100; } to { stroke-dashoffset: 0; } }

.cg-node { cursor: pointer; }
.cg-star-inner { transition: transform .2s; transform-box: fill-box; transform-origin: center; }
.cg-star-inner.hot { transform: scale(1.3); }
.cg-corona { animation: cgbreathe 4s ease-in-out infinite; transform-box: fill-box; transform-origin: center; }
@keyframes cgbreathe { 0%, 100% { opacity: .75; } 50% { opacity: 1; } }
.cg-spikes { transform-box: fill-box; transform-origin: center; animation: cgtwinkle 3s ease-in-out infinite; }
@keyframes cgtwinkle {
  0%, 100% { transform: scale(1); opacity: 1; }
  50% { transform: scale(.86); opacity: .72; }
}
.cg-ring { transform-box: fill-box; transform-origin: center; animation: cghalo 2.6s ease-out infinite; }
@keyframes cghalo {
  0% { transform: scale(.55); opacity: .9; }
  70% { transform: scale(1.7); opacity: 0; }
  100% { transform: scale(1.7); opacity: 0; }
}
.cg-nebshell { transform-box: fill-box; transform-origin: center; animation: cgspin 46s linear infinite; }
@keyframes cgspin { to { transform: rotate(360deg); } }

.cg-chips { position: absolute; display: flex; flex-wrap: wrap; justify-content: center; gap: 4px; }
.cg-chip {
  font-size: 11px; line-height: 18px; padding: 0 8px; border-radius: 999px;
  font-family: Consolas, monospace; cursor: pointer; white-space: nowrap;
  backdrop-filter: blur(4px);
}
.cg-chip-branch {
  color: var(--c);
  border: 1px solid color-mix(in srgb, var(--c) 45%, transparent);
  background: color-mix(in srgb, var(--c) 14%, rgba(5, 7, 15, .6));
}
.cg-chip-branch:hover { background: color-mix(in srgb, var(--c) 28%, transparent); }
.cg-chip-tag {
  color: #fbbf24; border: 1px solid rgba(251, 191, 36, .5);
  background: rgba(251, 191, 36, .12); box-shadow: 0 0 10px rgba(251, 191, 36, .3);
  cursor: default;
}

.cg-label { position: absolute; text-align: center; cursor: pointer; }
.cg-msg {
  color: #c9d4e3; font-size: 12px; font-weight: 500; line-height: 1.35;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
  text-shadow: 0 1px 3px rgba(0, 0, 0, .9);
}
.cg-label.hot .cg-msg { color: #fff; }
.cg-meta { font-size: 10.5px; color: #7d8794; margin-top: 2px; }
.cg-author { font-size: 10.5px; color: #5b6572; margin-top: 1px; }

.cg-detail {
  position: relative; z-index: 2; display: flex; align-items: center; gap: 12px;
  min-height: 38px; padding: 8px 16px; font-size: 12px;
  border-top: 1px solid rgba(148, 163, 184, .12);
  background: rgba(7, 10, 20, .7); backdrop-filter: blur(6px);
}
.detail-sha { color: #22d3ee; flex-shrink: 0; }
.detail-msg { color: #dfe7f1; flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.detail-meta { color: #8b949e; flex-shrink: 0; }
.detail-hint { color: #5b6572; }

.cg-empty { position: relative; z-index: 1; padding: 60px 0; }

/* 工作台交互模式：选中环 + PR 评审连线 */
.cg-sel { pointer-events: none; }
.cg-sel text { font-family: Consolas, monospace; }
.cg-prlayer { pointer-events: none; }
.cg-prline { animation: cgprflow 1.6s linear infinite; }
@keyframes cgprflow { from { stroke-dashoffset: 22; } to { stroke-dashoffset: 0; } }
.cg-prchip {
  position: absolute; transform: translate(-50%, -50%); z-index: 3;
  font-size: 11px; line-height: 18px; padding: 0 9px; border-radius: 999px;
  font-family: Consolas, monospace; cursor: pointer; white-space: nowrap;
  color: var(--c); border: 1px solid color-mix(in srgb, var(--c) 55%, transparent);
  background: color-mix(in srgb, var(--c) 16%, rgba(5, 7, 15, .78));
  backdrop-filter: blur(4px);
}
.cg-prchip:hover { background: color-mix(in srgb, var(--c) 30%, rgba(5, 7, 15, .8)); }

@media (prefers-reduced-motion: reduce) {
  .cg-strand, .cg-spikes, .cg-ring, .cg-corona, .cg-nebshell, .cg-prline { animation: none; }
  .cg-spark { display: none; }
}
</style>