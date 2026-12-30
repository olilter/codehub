<template>
  <div v-loading="loading" class="cg-shell" element-loading-background="rgba(10, 11, 13, .6)">
    <div v-if="commits.length" class="cg-legend">
      <span v-for="b in branches" :key="b.name" class="lg-branch" :title="'浏览 ' + b.name" @click="onRefClick(b)">
        <i class="lg-dot" :style="{ background: colorOfSha[b.sha] || 'var(--primary)' }"></i>
        {{ b.name }}
        <em v-if="b.isDefault">默认</em>
      </span>
      <span v-if="tags.length" class="lg-tag"><Tag :size="11" /> {{ tags.length }} 个标签</span>
      <button v-if="hasOffsets" class="lg-reset" type="button" @click="resetLayout">重置布局</button>
      <div class="spacer"></div>
      <span class="lg-count">{{ commits.length }} 个提交<template v-if="truncated">（仅最近 {{ commits.length }} 条）</template></span>
      <span class="lg-time">时间 →</span>
    </div>

    <div v-if="commits.length" ref="scrollRef" class="cg-scroll" :class="{ dragging: isDragging }"
         tabindex="0" role="region" aria-label="提交图谱，可用方向键滚动，或按住鼠标拖动平移"
         @pointerdown="onPointerDown" @pointermove="onPointerMove" @pointerup="onPointerUp" @pointercancel="onPointerUp">
      <div class="cg-body" :style="{ width: graph.width + 'px', height: graph.height + 'px' }">
        <svg class="cg-svg" :width="graph.width" :height="graph.height">
          <defs>
            <marker id="cgArrO" viewBox="0 0 8 8" refX="6.5" refY="4" markerWidth="6" markerHeight="6" orient="auto">
              <path d="M0,0.6 L7.4,4 L0,7.4 Z" fill="#2bb8a8" />
            </marker>
            <marker id="cgArrR" viewBox="0 0 8 8" refX="6.5" refY="4" markerWidth="6" markerHeight="6" orient="auto">
              <path d="M0,0.6 L7.4,4 L0,7.4 Z" fill="#fbbf24" />
            </marker>
          </defs>

          <!-- 提交连线：主线稍粗，分支细线，缺失父提交用虚线 -->
          <g>
            <path v-for="(p, i) in graph.paths" :key="'l' + i" :d="p.d" fill="none"
                  :stroke="p.color" :stroke-width="p.main ? 1.8 : 1.4" stroke-linecap="round"
                  :stroke-dasharray="p.stub ? '3 5' : null"
                  :opacity="edgeOpacity(p)" />
          </g>

          <!-- 提交节点：普通小圆点；分支头/合并提交加细环；标签用琥珀色环 -->
          <g v-for="n in graph.nodes" :key="n.sha" :transform="`translate(${n.x},${n.y})`"
             class="cg-node" @mouseenter="hoverSha = n.sha" @mouseleave="hoverSha = ''"
             @pointerdown.stop="onNodeDown($event, n)" @click="onNodeClick(n.sha)">
            <title>{{ n.shortMessage }}（拖动调整位置）</title>
            <g class="cg-node-inner" :class="{ hot: hoverSha === n.sha }">
              <circle v-if="n.tier > 1 || n.isMerge" :r="n.r + 4" class="cg-node-halo" fill="none"
                      :stroke="n.tagged ? '#fbbf24' : n.color" stroke-width="1.2" />
              <circle :r="n.r" :fill="n.color" />
            </g>
            <g v-if="interactive && selIndex(n.sha) !== -1" class="cg-sel">
              <circle r="12" fill="rgba(43, 184, 168, .14)" />
              <circle r="12" fill="none" stroke="#5eead4" stroke-width="1.5" />
              <circle cx="11" cy="-11" r="7" fill="#0c3d38" stroke="#5eead4" stroke-width="1" />
              <text x="11" y="-11" text-anchor="middle" dominant-baseline="central" fill="#d9fff7" font-size="9" font-weight="700">{{ selIndex(n.sha) + 1 }}</text>
            </g>
            <circle r="16" fill="transparent" />
          </g>

          <!-- PR 评审连线：源分支头 → 目标分支头 -->
          <g v-if="prPaths.length" class="cg-prlayer">
            <path v-for="l in prPaths" :key="'pr' + l.id" :d="l.d" fill="none"
                  :stroke="l.color" stroke-width="1.5" stroke-dasharray="6 5"
                  :marker-end="l.status === 'REVIEWING' ? 'url(#cgArrR)' : 'url(#cgArrO)'" opacity=".8" />
          </g>
        </svg>

        <!-- PR 连线徽章（弧线中点，点击进 PR 详情） -->
        <div v-for="l in prPaths" :key="'pc' + l.id" class="cg-prchip"
             :style="{ left: l.mx + 'px', top: l.my + 'px', '--c': l.color }"
             :title="l.title + '（' + l.sourceBranch + ' → ' + l.targetBranch + '）'"
             @click.stop="goPr(l)">PR #{{ l.number }}</div>

        <!-- 分支/标签徽章（节点上方） -->
        <div v-for="n in graph.nodes" :key="'c' + n.sha" class="cg-chips"
             :style="{ left: labelLeft(n.x) + 'px', top: (n.y - 44) + 'px', width: (COL_W - 16) + 'px' }">
          <span v-for="b in refsBySha[n.sha]?.branches || []" :key="'b' + b.name"
                class="cg-chip cg-chip-branch" :style="{ '--c': colorOfSha[b.sha] || n.color }"
                @click.stop="onRefClick(b)"><i class="cg-chip-dot"></i>{{ b.name }}</span>
          <span v-for="t in refsBySha[n.sha]?.tags || []" :key="'t' + t.name"
                class="cg-chip cg-chip-tag" :title="t.message || t.name"><Tag :size="11" /> {{ t.name }}</span>
        </div>

        <!-- 提交信息（节点下方） -->
        <div v-for="n in graph.nodes" :key="'m' + n.sha" class="cg-label" :class="{ hot: hoverSha === n.sha }"
             :style="{ left: labelLeft(n.x) + 'px', top: (n.y + 18) + 'px', width: (COL_W - 16) + 'px' }"
             @mouseenter="hoverSha = n.sha" @mouseleave="hoverSha = ''" @click="onNodeClick(n.sha)">
          <div class="cg-msg" :title="n.message">{{ n.shortMessage }}</div>
          <div class="cg-meta mono">{{ n.shortSha }} · {{ timeAgo(n.time) }}</div>
          <div class="cg-author">{{ n.authorName }}<template v-if="n.isMerge"> · 合并</template></div>
        </div>
      </div>
    </div>

    <!-- 底部提交详情条：悬停节点时显示，不遮挡图谱 -->
    <div v-if="commits.length" class="cg-detail">
      <template v-if="hoverNode">
        <span class="detail-sha mono">{{ hoverNode.shortSha }}</span>
        <span class="detail-msg" :title="hoverNode.message">{{ hoverNode.message }}</span>
        <span class="detail-meta">{{ hoverNode.authorName }} · {{ fmtTime(hoverNode.time) }}</span>
        <span v-if="hoverNode.parentShas.length > 1" class="detail-meta mono">
          父提交 {{ hoverNode.parentShas.map(s => s.slice(0, 7)).join(' + ') }}
        </span>
      </template>
      <span v-else class="detail-hint">{{ interactive ? '单击选中 · 拖动排布 · 选两个可对比或发起 PR · 空白拖动平移' : '悬停查看详情 · 拖动节点排布 · 空白拖动平移' }}</span>
    </div>

    <el-empty v-if="!loading && !commits.length" description="暂无提交" class="cg-empty" />
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import Tag from '~icons/lucide/tag'
import api from '../api'
import { fmtTime, timeAgo } from '../utils/format'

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
const offsets = reactive({})
const viewport = reactive({ w: 0, h: 0 })
const hasOffsets = computed(() => Object.keys(offsets).length > 0)
function resetLayout() {
  for (const k in offsets) delete offsets[k]
}

/* 观测画布可视区域，保证画布范围与可拖动范围一致 */
let ro = null
let observedEl = null
function observeCanvas() {
  if (!scrollRef.value || observedEl === scrollRef.value) return
  ro?.disconnect()
  observedEl = scrollRef.value
  ro = new ResizeObserver(entries => {
    const r = entries[0].contentRect
    viewport.w = r.width
    viewport.h = r.height
  })
  ro.observe(scrollRef.value)
}

const COL_W = 172
const LANE_H = 150
const PAD_X = 70
const PAD_Y = 84
/* 泳道配色：主线孔雀青，其余低饱和辅助色，避免霓虹感 */
const PALETTE = ['#2bb8a8', '#6b8fd6', '#c49a5f', '#7aa874', '#b9798c', '#9386c4', '#6a9eab', '#bf7f65', '#98a86a', '#5fa6c2']

async function load() {
  loading.value = true
  try {
    const g = await api.get(`/repos/${props.repoId}/code/graph`, { params: { limit: 300 } })
    commits.value = g.commits
    branches.value = g.branches
    tags.value = g.tags
    truncated.value = g.truncated
    resetLayout()
    await nextTick()
    observeCanvas()
    if (scrollRef.value) scrollRef.value.scrollLeft = scrollRef.value.scrollWidth
  } finally { loading.value = false }
}

function edgePath(x1, y1, x2, y2) {
  const dx = x2 - x1, dy = y2 - y1
  if (Math.abs(dy) < 0.5) return `M ${x1} ${y1} L ${x2} ${y2}`
  if (Math.abs(dx) < 24) {
    const c = dy * 0.4
    return `M ${x1} ${y1} C ${x1} ${y1 + c}, ${x2} ${y2 - c}, ${x2} ${y2}`
  }
  const dir = dx > 0 ? 1 : -1
  const bend = Math.min(Math.abs(dx) * 0.45, 140)
  return `M ${x1} ${y1} C ${x1 + dir * bend} ${y1}, ${x2 - dir * bend} ${y2}, ${x2} ${y2}`
}

/* ---------- 横向泳道基础布局：最旧在左，最新在右 ---------- */
const layout = computed(() => {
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
    nodes.push({ ...c, i, lane, ci, color: PALETTE[ci], bx: X(i), by: Y(lane) })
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
      edges.push({ child: i, childSha: c.sha, parentSha: p, stubLane: tl, stubY: Y(tl), ci: k === 0 ? ci : lanes[tl].ci })
    })
  })
  let maxLane = 0
  nodes.forEach(nd => { maxLane = Math.max(maxLane, nd.lane) })
  edges.forEach(e => { maxLane = Math.max(maxLane, e.stubLane) })
  // 层级：默认HEAD/标签 > 其他HEAD/合并 > 普通提交
  const tagSet = new Set(tags.value.map(t => t.sha))
  const headSet = new Set(branches.value.map(b => b.sha))
  nodes.forEach(nd => {
    nd.tagged = tagSet.has(nd.sha)
    nd.isHead = headSet.has(nd.sha)
    nd.isMerge = nd.parentShas.length > 1
    nd.main = nd.ci === mainCi
    nd.tier = (nd.isHead && nd.main) || nd.tagged ? 3 : (nd.isHead || nd.isMerge ? 2 : 1)
    nd.r = nd.tier === 3 ? 5.5 : (nd.tier === 2 ? 4.5 : 3.5)
  })
  return {
    nodes, edges, mainCi,
    width: Math.max(PAD_X * 2 + (n - 1) * COL_W, COL_W * 2),
    height: Math.max(PAD_Y + maxLane * LANE_H + 96, 280)
  }
})

const canvasW = computed(() => Math.max(layout.value.width, viewport.w))
const canvasH = computed(() => Math.max(layout.value.height, viewport.h))
const labelLeft = x => Math.min(Math.max(x - COL_W / 2 + 8, 8), Math.max(8, canvasW.value - COL_W + 8))

/* 节点偏移叠加后的最终画布坐标与边路径（拖动时实时重算） */
const graph = computed(() => {
  const base = layout.value
  const nodes = base.nodes.map(nd => {
    const off = offsets[nd.sha]
    return { ...nd, x: nd.bx + (off?.dx || 0), y: nd.by + (off?.dy || 0) }
  })
  const bySha = new Map(nodes.map(nd => [nd.sha, nd]))
  const paths = base.edges.map(e => {
    const child = bySha.get(e.childSha)
    const parent = bySha.get(e.parentSha)
    const stub = !parent
    const x2 = child.x, y2 = child.y
    const x1 = stub ? x2 - COL_W * 0.55 : parent.x
    const y1 = stub ? e.stubY : parent.y
    return {
      ...e, stub, x1, y1, x2, y2,
      d: edgePath(x1, y1, x2, y2),
      main: e.ci === base.mainCi,
      color: PALETTE[e.ci]
    }
  })
  return { nodes, paths, width: canvasW.value, height: canvasH.value }
})

const refsBySha = computed(() => {
  const m = {}
  branches.value.forEach(b => { (m[b.sha] ||= { branches: [], tags: [] }).branches.push(b) })
  tags.value.forEach(t => { (m[t.sha] ||= { branches: [], tags: [] }).tags.push(t) })
  return m
})
const colorOfSha = computed(() => Object.fromEntries(graph.value.nodes.map(nd => [nd.sha, nd.color])))
const hoverNode = computed(() => graph.value.nodes.find(nd => nd.sha === hoverSha.value) || null)

/* 画布交互：拖动节点自由排布，按住空白平移画布 */
const isDragging = ref(false)
const drag = { active: false, mode: '', moved: false, x: 0, y: 0, sl: 0, st: 0, sha: '', bx: 0, by: 0, baseDx: 0, baseDy: 0 }
function onPointerDown(e) {
  if (e.button !== 0 || !scrollRef.value) return
  drag.active = true
  drag.mode = 'pan'
  drag.moved = false
  drag.x = e.clientX
  drag.y = e.clientY
  drag.sl = scrollRef.value.scrollLeft
  drag.st = scrollRef.value.scrollTop
  // 不立即捕获指针：捕获会把 click 重定向到容器，吞掉节点/标签的点击；超过拖动阈值再捕获
}
function onNodeDown(e, n) {
  if (e.button !== 0 || !scrollRef.value) return
  e.stopPropagation()
  drag.active = true
  drag.mode = 'node'
  drag.moved = false
  drag.sha = n.sha
  drag.bx = n.bx
  drag.by = n.by
  drag.x = e.clientX
  drag.y = e.clientY
  drag.baseDx = offsets[n.sha]?.dx || 0
  drag.baseDy = offsets[n.sha]?.dy || 0
  hoverSha.value = n.sha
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
  if (drag.mode === 'node') {
    if (!drag.moved) return
    const nx = Math.min(Math.max(drag.bx + drag.baseDx + dx, 24), canvasW.value - 24)
    const ny = Math.min(Math.max(drag.by + drag.baseDy + dy, 52), canvasH.value - 70)
    offsets[drag.sha] = { dx: nx - drag.bx, dy: ny - drag.by }
    return
  }
  scrollRef.value.scrollLeft = drag.sl - dx
  scrollRef.value.scrollTop = drag.st - dy
}
function onPointerUp(e) {
  drag.active = false
  drag.mode = ''
  isDragging.value = false
  if (scrollRef.value?.hasPointerCapture(e.pointerId)) scrollRef.value.releasePointerCapture(e.pointerId)
}

function isHot(p) {
  return hoverSha.value && (p.childSha === hoverSha.value || p.parentSha === hoverSha.value)
}
function edgeOpacity(p) {
  if (hoverSha.value) return isHot(p) ? 0.9 : 0.14
  if (p.stub) return 0.28
  return p.main ? 0.85 : 0.48
}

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
    const color = l.status === 'REVIEWING' ? '#fbbf24' : '#2bb8a8'
    return { ...l, d, color, mx: (s.x + t.x) / 2, my: (sy + ty) / 2 - bow * 0.75 }
  }).filter(Boolean)
})
defineExpose({ reload: load })

watch(() => props.repoId, load)
onMounted(load)
onBeforeUnmount(() => ro?.disconnect())
</script>

<style scoped>
.cg-shell {
  position: relative; overflow: hidden; min-height: 380px;
  border: 1px solid var(--border); border-radius: var(--radius); margin-bottom: var(--space-4);
  background: var(--bg-soft);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .03), 0 1px 2px rgba(0, 0, 0, .35);
}

.cg-legend {
  position: relative; z-index: 2; display: flex; align-items: center; flex-wrap: wrap; gap: 6px 14px;
  padding: 10px 16px; border-bottom: 1px solid var(--border);
  background: var(--card);
  font-size: 12.5px;
}
.lg-branch {
  display: inline-flex; align-items: center; gap: 6px; color: var(--text-soft);
  cursor: pointer; font-family: var(--font-mono); transition: color 150ms ease;
}
.lg-branch:hover { color: var(--text); }
.lg-branch em {
  font-style: normal; font-size: 10.5px; color: var(--primary-bright);
  border: 1px solid rgba(var(--primary-bright-rgb), .35); border-radius: var(--radius-xs); padding: 0 4px;
}
.lg-dot { width: 7px; height: 7px; border-radius: var(--radius-full); flex-shrink: 0; }
.lg-tag { display: inline-flex; align-items: center; gap: 4px; color: var(--warning); }
.lg-reset {
  background: none; border: 1px solid var(--border-bright); border-radius: var(--radius-sm);
  padding: 1px 8px; font-family: inherit; font-size: 11.5px; color: var(--muted);
  cursor: pointer; transition: color 150ms ease, border-color 150ms ease;
}
.lg-reset:hover { color: var(--text); border-color: var(--primary); }
.lg-count { color: var(--muted); font-size: 12px; }
.lg-time { color: var(--muted); font-size: 11.5px; letter-spacing: 1px; }

.cg-scroll { position: relative; z-index: 1; overflow: auto; max-height: 72vh; cursor: grab; }
.cg-scroll.dragging { cursor: grabbing; }
.cg-body {
  position: relative; user-select: none; -webkit-user-select: none; flex: none;
  background-image: radial-gradient(circle, rgba(255, 255, 255, .05) 1px, transparent 1px);
  background-size: 22px 22px;
}
.cg-svg { position: absolute; left: 0; top: 0; }

.cg-node { cursor: grab; touch-action: none; }
.cg-node:active, .cg-scroll.dragging .cg-node { cursor: grabbing; }
.cg-node-inner { transition: transform 160ms var(--ease-out); transform-box: fill-box; transform-origin: center; }
.cg-node-inner.hot { transform: scale(1.25); }
.cg-node-halo { opacity: .55; }
.cg-node-inner.hot .cg-node-halo { opacity: .9; }

.cg-chips { position: absolute; display: flex; flex-wrap: wrap; justify-content: center; gap: 4px; }
.cg-chip {
  display: inline-flex; align-items: center; gap: 4px; max-width: 100%;
  font-size: 11px; line-height: 18px; padding: 0 7px; border-radius: 5px;
  font-family: var(--font-mono); cursor: pointer; white-space: nowrap;
  overflow: hidden; text-overflow: ellipsis;
}
.cg-chip-branch {
  color: var(--text-soft); border: 1px solid var(--border-bright); background: var(--card);
  transition: border-color 150ms ease, color 150ms ease;
}
.cg-chip-branch:hover { border-color: var(--c); color: var(--text); }
.cg-chip-dot { width: 6px; height: 6px; border-radius: var(--radius-full); background: var(--c); flex-shrink: 0; }
.cg-chip-tag {
  color: var(--warning); border: 1px solid rgba(var(--warning-rgb), .32);
  background: rgba(var(--warning-rgb), .08); cursor: default;
}

.cg-label { position: absolute; text-align: center; cursor: pointer; }
.cg-msg {
  color: var(--text-soft); font-size: 12px; font-weight: 500; line-height: 1.35;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
}
.cg-label.hot .cg-msg { color: var(--text); }
.cg-meta { font-size: 10.5px; color: var(--muted); margin-top: 2px; }
.cg-author { font-size: 10.5px; color: var(--muted); opacity: .75; margin-top: 1px; }

.cg-detail {
  position: relative; z-index: 2; display: flex; align-items: center; gap: 12px;
  min-height: 38px; padding: 8px 16px; font-size: 12px;
  border-top: 1px solid var(--border);
  background: var(--card);
}
.detail-sha { color: var(--primary-bright); flex-shrink: 0; }
.detail-msg { color: var(--text); flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.detail-meta { color: var(--muted); flex-shrink: 0; }
.detail-hint { color: var(--muted); }

.cg-empty { position: relative; z-index: 1; padding: 60px 0; }

/* 工作台交互模式：选中环 + PR 评审连线 */
.cg-sel { pointer-events: none; }
.cg-sel text { font-family: var(--font-mono); }
.cg-prlayer { pointer-events: none; }
.cg-prchip {
  position: absolute; transform: translate(-50%, -50%); z-index: 3;
  display: inline-flex; align-items: center; gap: 5px;
  font-size: 11px; line-height: 18px; padding: 0 8px; border-radius: var(--radius-sm);
  font-family: var(--font-mono); cursor: pointer; white-space: nowrap;
  color: var(--text); border: 1px solid color-mix(in srgb, var(--c) 50%, var(--border));
  background: var(--card); transition: border-color 150ms ease;
}
.cg-prchip::before {
  content: ''; width: 6px; height: 6px; border-radius: var(--radius-full); background: var(--c);
}
.cg-prchip:hover { border-color: var(--c); }

@media (prefers-reduced-motion: reduce) {
  .cg-node-inner { transition: none; }
  .cg-node-inner.hot { transform: none; }
}
</style>
