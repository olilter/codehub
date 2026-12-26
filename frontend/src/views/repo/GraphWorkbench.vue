<template>
  <!-- 全屏时 Teleport 到 body：脱离 .page 子树，避免祖先 stacking context / containing block 影响 fixed 定位 -->
  <Teleport to="body" :disabled="!isFull">
  <div class="gw" :class="{ full: isFull }" ref="gwRoot">
    <div v-if="isFull" class="gw-space">
      <div class="gw-nebula"></div>
      <div class="gw-nebula gw-nebula-b"></div>
      <canvas class="gw-sky" ref="skyCanvas"></canvas>
    </div>
    <div class="gw-main">
      <div class="gw-bar">
        <span class="muted" style="font-size:12.5px">单击恒星选中提交 · 选中两颗可对比或发起 PR · 合并始终走 PR 评审流程</span>
        <div class="spacer"></div>
        <el-button size="small" :icon="RefreshCw" :loading="refreshing" @click="refresh">刷新</el-button>
        <el-button size="small" :icon="isFull ? Minimize2 : Maximize2" @click="isFull = !isFull">
          {{ isFull ? '退出全屏' : '全屏' }}
        </el-button>
      </div>
      <CommitGraph :key="graphKey" :repo-id="repoId" interactive
                   :selected-shas="selected" :pr-links="prLinks" @select="onSelect" />
    </div>

    <aside class="gw-panel card">
      <!-- 未选中：说明 + 活跃 PR -->
      <template v-if="!selected.length">
        <h3 class="gw-title">星图工作台</h3>
        <p class="muted gw-desc">星图是评审流程的可视化入口：单击恒星查看提交详情与变更文件，在节点上建分支/标签，选中两颗恒星对比差异或发起 PR。</p>
        <div class="gw-sec">
          <div class="gw-sec-head">进行中的合并请求</div>
          <div v-if="!activePrs.length" class="muted" style="font-size:12.5px">暂无进行中的 PR</div>
          <div v-for="p in activePrs" :key="p.id" class="gw-pr" @click="goPr(p)">
            <i class="gw-dot" :style="{ background: prColor(p.status) }"></i>
            <div style="min-width:0;flex:1">
              <div class="gw-pr-title">#{{ p.number }} {{ p.title }}</div>
              <div class="muted mono" style="font-size:11px">{{ p.sourceBranch }} → {{ p.targetBranch }}</div>
            </div>
            <el-tag size="small" :type="p.status === 'REVIEWING' ? 'warning' : 'info'" effect="plain">
              {{ p.status === 'REVIEWING' ? '评审中' : '开放' }}
            </el-tag>
          </div>
          <div class="gw-legend muted">
            <span><i class="gw-dot" style="background:#6366f1"></i>开放连线</span>
            <span><i class="gw-dot" style="background:#fbbf24"></i>评审中连线</span>
          </div>
        </div>
      </template>

      <!-- 单选：提交详情 + 变更文件 + 节点操作 -->
      <template v-else-if="selected.length === 1">
        <div class="flex gw-panel-head">
          <span class="mono gw-sha">{{ shortSha(selected[0]) }}</span>
          <el-tag v-if="headBranches(selected[0]).length" size="small" type="success" effect="plain">分支头</el-tag>
          <div class="spacer"></div>
          <el-button size="small" text :icon="X" title="取消选中" @click="selected = []" />
        </div>
        <template v-if="detailOf(selected[0])?.info">
          <div class="gw-msg">{{ detailOf(selected[0]).info.message }}</div>
          <div class="muted" style="font-size:12px;margin-top:6px">
            {{ detailOf(selected[0]).info.authorName }} · {{ fmtTime(detailOf(selected[0]).info.time) }}
          </div>
          <div class="gw-refs" v-if="headBranches(selected[0]).length || tagsAt(selected[0]).length">
            <el-tag v-for="b in headBranches(selected[0])" :key="b.name" size="small" effect="plain" class="mono">{{ b.name }}</el-tag>
            <el-tag v-for="t in tagsAt(selected[0])" :key="t.name" size="small" type="warning" effect="plain" class="mono">✦ {{ t.name }}</el-tag>
          </div>
          <div class="gw-parents muted" v-if="detailOf(selected[0]).info.parentShas?.length">
            父提交
            <a v-for="p in detailOf(selected[0]).info.parentShas" :key="p" class="mono gw-link" @click="selectOnly(p)">{{ shortSha(p) }}</a>
          </div>
        </template>
        <div v-else v-loading="true" style="min-height:60px"></div>

        <div class="gw-sec" v-if="detailOf(selected[0])?.diff">
          <div class="gw-sec-head">
            变更文件
            <span class="muted" style="font-weight:400">
              {{ detailOf(selected[0]).diff.fileCount }} 个
              <span style="color:#3fb950">+{{ detailOf(selected[0]).diff.additions }}</span>
              <span style="color:#f85149">-{{ detailOf(selected[0]).diff.deletions }}</span>
            </span>
          </div>
          <div v-for="f in detailOf(selected[0]).diff.files" :key="f.newPath || f.oldPath"
               class="gw-file" title="在此版本中查看该文件" @click="openFile(selected[0], f)">
            <el-tag size="small" :type="changeTag(f.changeType)" effect="plain">{{ changeLabel[f.changeType] || f.changeType }}</el-tag>
            <span class="mono gw-file-path" :title="f.newPath || f.oldPath">{{ f.newPath || f.oldPath }}</span>
            <span class="mono gw-file-num"><em class="add">+{{ f.additions }}</em> <em class="del">-{{ f.deletions }}</em></span>
          </div>
        </div>

        <div class="gw-actions">
          <el-button size="small" :icon="Folder" @click="browseCode(selected[0])">浏览此版本</el-button>
          <el-button size="small" :icon="FileDiff" @click="showCommitDiff(selected[0])">查看 Diff</el-button>
          <template v-if="canDevelop">
            <el-button size="small" :icon="GitBranchIcon" @click="openCreate('branch', selected[0])">建分支</el-button>
            <el-button size="small" :icon="TagIcon" @click="openCreate('tag', selected[0])">建标签</el-button>
            <el-button v-if="headBranches(selected[0]).length" size="small" type="primary" :icon="GitPullRequest" @click="prFromSingle(selected[0])">发起 PR</el-button>
          </template>
        </div>
        <div class="muted gw-tip">再单击一颗恒星，可与该提交对比差异</div>
      </template>

      <!-- 双选：对比 + 双向发起 PR -->
      <template v-else>
        <div class="flex gw-panel-head">
          <span style="font-weight:600">对比两颗恒星</span>
          <div class="spacer"></div>
          <el-button size="small" text :icon="X" title="清空选择" @click="selected = []" />
        </div>
        <div v-for="(sha, k) in selected" :key="sha" class="gw-sel-card">
          <div class="flex">
            <span class="gw-order">{{ k + 1 }}</span>
            <span class="mono gw-sha">{{ shortSha(sha) }}</span>
            <div class="spacer"></div>
            <el-button size="small" text :icon="X" title="取消选中" @click="toggle(sha)" />
          </div>
          <div class="gw-msg-sm">{{ detailOf(sha)?.info?.shortMessage || '加载中…' }}</div>
          <div class="gw-refs" v-if="headBranches(sha).length">
            <el-tag v-for="b in headBranches(sha)" :key="b.name" size="small" effect="plain" class="mono">{{ b.name }}</el-tag>
          </div>
        </div>
        <div class="gw-actions">
          <el-button type="primary" size="small" :icon="FileDiff" :loading="diffLoading" @click="compare">对比差异（1 → 2）</el-button>
          <template v-if="canDevelop">
            <el-button v-for="opt in prOptions" :key="opt.label" size="small" :icon="GitPullRequest" @click="goPrCreate(opt)">{{ opt.label }}</el-button>
          </template>
        </div>
        <div class="muted gw-tip" v-if="canDevelop && !prOptions.length">两颗恒星都不是分支头，无法直接发起 PR，可先在节点上建分支。</div>
        <div class="muted gw-tip">差异方向：先选（base）→ 后选（head）</div>
      </template>
    </aside>

    <!-- 建分支/标签 -->
    <el-dialog v-model="createOpen" :title="`${createType === 'branch' ? '在此提交建分支' : '在此提交建标签'} · ${shortSha(createSha)}`" width="420px">
      <el-form label-width="70px" @submit.prevent>
        <el-form-item :label="createType === 'branch' ? '分支名' : '标签名'">
          <el-input v-model="createName" :placeholder="createType === 'branch' ? '如 feature/login' : '如 v1.1.0'" @keyup.enter="submitCreate" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createOpen = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>

    <!-- Diff 弹窗 -->
    <el-dialog v-model="diffOpen" :title="diffTitle" width="80%" top="6vh">
      <div v-loading="diffLoading" style="min-height:120px">
        <DiffViewer v-if="diffData" :diff="diffData" />
        <el-empty v-else-if="!diffLoading" description="无差异内容" />
      </div>
    </el-dialog>
  </div>
  </Teleport>
</template>

<script setup>
import { computed, inject, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import RefreshCw from '~icons/lucide/refresh-cw'
import Maximize2 from '~icons/lucide/maximize-2'
import Minimize2 from '~icons/lucide/minimize-2'
import X from '~icons/lucide/x'
import Folder from '~icons/lucide/folder'
import FileDiff from '~icons/lucide/file-diff'
import GitBranchIcon from '~icons/lucide/git-branch'
import TagIcon from '~icons/lucide/tag'
import GitPullRequest from '~icons/lucide/git-pull-request'
import api from '../../api'
import CommitGraph from '../../components/CommitGraph.vue'
import DiffViewer from '../../components/DiffViewer.vue'
import { startStarSky } from '../../components/starSky'

const repoId = inject('repoId')
const repo = inject('repo')
const canDevelop = inject('canDevelop')
const router = useRouter()

const graphKey = ref(0)
const refreshing = ref(false)
const isFull = ref(false)
const selected = ref([])
const branches = ref([])
const tags = ref([])
const activePrs = ref([])
const details = reactive({})

const changeLabel = { ADD: '新增', MODIFY: '修改', DELETE: '删除', RENAME: '重命名', COPY: '复制' }
function changeTag(t) { return { ADD: 'success', DELETE: 'danger', MODIFY: 'warning', RENAME: 'info' }[t] || 'info' }
function shortSha(s) { return (s || '').slice(0, 7) }
function fmtTime(t) { return t ? new Date(t).toLocaleString('zh-CN', { hour12: false }) : '' }
function prColor(s) { return s === 'REVIEWING' ? '#fbbf24' : '#6366f1' }
function detailOf(sha) { return details[sha] }
function headBranches(sha) { return branches.value.filter(b => b.sha === sha) }
function tagsAt(sha) { return tags.value.filter(t => t.sha === sha) }

/* PR 连线：按分支名映射到提交 sha，分支已删除的 PR 不画线 */
const prLinks = computed(() => {
  const shaOf = {}
  branches.value.forEach(b => { shaOf[b.name] = b.sha })
  return activePrs.value
    .filter(p => shaOf[p.sourceBranch] && shaOf[p.targetBranch])
    .map(p => ({
      id: p.id, number: p.number, title: p.title, status: p.status,
      sourceBranch: p.sourceBranch, targetBranch: p.targetBranch,
      sourceSha: shaOf[p.sourceBranch], targetSha: shaOf[p.targetBranch]
    }))
})

async function loadRefs() {
  branches.value = await api.get(`/repos/${repoId.value}/code/branches`)
  tags.value = await api.get(`/repos/${repoId.value}/code/tags`)
}
async function loadPrs() {
  const open = await api.get(`/repos/${repoId.value}/prs`, { params: { status: 'OPEN' } })
  const reviewing = await api.get(`/repos/${repoId.value}/prs`, { params: { status: 'REVIEWING' } })
  activePrs.value = [...open, ...reviewing]
}
async function loadDetail(sha) {
  if (details[sha]) return
  details[sha] = { info: null, diff: null }
  details[sha].info = await api.get(`/repos/${repoId.value}/code/commits/${sha}`)
  try {
    details[sha].diff = await api.get(`/repos/${repoId.value}/code/commits/${sha}/diff`)
  } catch { /* 初始提交等场景可能无 diff */ }
}

function toggle(sha) {
  const i = selected.value.indexOf(sha)
  if (i !== -1) selected.value.splice(i, 1)
  else if (selected.value.length < 2) selected.value.push(sha)
  else selected.value = [selected.value[1], sha]
}
function onSelect(sha) { toggle(sha) }
function selectOnly(sha) { selected.value = [sha] }
watch(selected, shas => shas.forEach(loadDetail), { deep: true })

/* 双选时的 PR 选项：两颗都是分支头则双向，否则尝试以分支头为源、默认分支为目标 */
const prOptions = computed(() => {
  if (selected.value.length !== 2) return []
  const [a, b] = selected.value
  const ba = headBranches(a), bb = headBranches(b)
  const def = repo.value?.defaultBranch || 'master'
  const opts = []
  const push = (s, t) => {
    if (s.name !== t.name && !opts.some(o => o.source === s.name && o.target === t.name)) {
      opts.push({ label: `PR: ${s.name} → ${t.name}`, source: s.name, target: t.name })
    }
  }
  for (const s of ba) for (const t of bb) push(s, t)
  for (const s of bb) for (const t of ba) push(s, t)
  if (!opts.length) {
    if (ba.length && ba[0].name !== def) opts.push({ label: `PR: ${ba[0].name} → ${def}`, source: ba[0].name, target: def })
    else if (bb.length && bb[0].name !== def) opts.push({ label: `PR: ${bb[0].name} → ${def}`, source: bb[0].name, target: def })
  }
  return opts.slice(0, 4)
})

async function refresh() {
  refreshing.value = true
  try {
    await Promise.all([loadRefs(), loadPrs()])
    graphKey.value++
  } finally { refreshing.value = false }
}

function onKey(e) { if (e.key === 'Escape' && isFull.value) isFull.value = false }
const gwRoot = ref(null)
const skyCanvas = ref(null)
let stopSky = null
watch(isFull, async v => {
  document.body.style.overflow = v ? 'hidden' : ''
  stopSky?.()
  stopSky = null
  if (v) {
    await nextTick()
    stopSky = startStarSky(skyCanvas.value, gwRoot.value, { drift: true, lively: true })
  }
})

function browseCode(sha) { router.push(`/repo/${repoId.value}/code?ref=${sha}`) }
function openFile(sha, f) {
  if (f.changeType === 'DELETE') return browseCode(sha)
  const p = f.newPath || f.oldPath
  router.push(`/repo/${repoId.value}/code?ref=${sha}&file=${encodeURIComponent(p)}`)
}
function goPr(p) { router.push(`/repo/${repoId.value}/pr/${p.id}`) }
function goPrCreate(opt) {
  const query = {}
  if (opt.source) query.source = opt.source
  if (opt.target) query.target = opt.target
  router.push({ path: `/repo/${repoId.value}/pr/new`, query })
}
function prFromSingle(sha) {
  const bs = headBranches(sha)
  const def = repo.value?.defaultBranch || 'master'
  const b = bs.find(x => !x.isDefault) || bs[0]
  if (b.isDefault) goPrCreate({ target: b.name })
  else goPrCreate({ source: b.name, target: def })
}

/* Diff 弹窗 */
const diffOpen = ref(false)
const diffLoading = ref(false)
const diffData = ref(null)
const diffTitle = ref('')
async function showCommitDiff(sha) {
  diffTitle.value = `提交 ${shortSha(sha)} 的变更`
  diffData.value = null
  diffOpen.value = true
  diffLoading.value = true
  try {
    await loadDetail(sha)
    diffData.value = details[sha]?.diff || null
  } finally { diffLoading.value = false }
}
async function compare() {
  const [a, b] = selected.value
  diffTitle.value = `差异对比 ${shortSha(a)} → ${shortSha(b)}`
  diffData.value = null
  diffOpen.value = true
  diffLoading.value = true
  try {
    diffData.value = await api.get(`/repos/${repoId.value}/code/diff`, { params: { base: a, head: b, direct: true } })
  } finally { diffLoading.value = false }
}

/* 建分支/标签 */
const createOpen = ref(false)
const createType = ref('branch')
const createSha = ref('')
const createName = ref('')
const creating = ref(false)
function openCreate(type, sha) {
  createType.value = type
  createSha.value = sha
  createName.value = ''
  createOpen.value = true
}
async function submitCreate() {
  const name = createName.value.trim()
  if (!name) return ElMessage.warning('请输入名称')
  creating.value = true
  try {
    const url = createType.value === 'branch' ? 'branches' : 'tags'
    await api.post(`/repos/${repoId.value}/code/${url}`, { name, fromRef: createSha.value })
    ElMessage.success(createType.value === 'branch' ? '分支已创建' : '标签已创建')
    createOpen.value = false
    await loadRefs()
    graphKey.value++
  } finally { creating.value = false }
}

onMounted(() => {
  loadRefs().catch(() => {})
  loadPrs().catch(() => {})
  window.addEventListener('keydown', onKey)
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKey)
  document.body.style.overflow = ''
  stopSky?.()
})
</script>

<style scoped>
.gw { display: flex; gap: 14px; align-items: flex-start; }
.gw-main { flex: 1; min-width: 0; }
.gw-bar { display: flex; align-items: center; gap: 8px; margin-bottom: 10px; }
.gw-panel {
  width: 320px; flex-shrink: 0; padding: 16px;
  max-height: calc(72vh + 120px); overflow: auto;
  position: sticky; top: 12px;
}
.gw-title { margin: 0 0 8px; font-size: 15px; }
.gw-desc { font-size: 12.5px; line-height: 1.7; margin: 0 0 4px; }
.gw-sec { margin-top: 14px; }
.gw-sec-head { display: flex; align-items: center; gap: 8px; font-size: 12.5px; font-weight: 600; margin-bottom: 8px; }
.gw-dot { width: 8px; height: 8px; border-radius: 50%; flex-shrink: 0; display: inline-block; }
.gw-pr {
  display: flex; align-items: center; gap: 8px;
  padding: 8px 10px; border: 1px solid var(--border); border-radius: 8px;
  margin-bottom: 6px; cursor: pointer;
}
.gw-pr:hover { border-color: var(--primary); }
.gw-pr-title { font-size: 12.5px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.gw-legend { display: flex; gap: 14px; font-size: 11.5px; margin-top: 8px; }
.gw-legend span { display: inline-flex; align-items: center; gap: 5px; }
.gw-panel-head { margin-bottom: 10px; }
.gw-sha { color: #22d3ee; font-size: 13px; }
.gw-msg { font-size: 13px; line-height: 1.6; white-space: pre-wrap; word-break: break-word; }
.gw-msg-sm { font-size: 12px; color: var(--muted); margin-top: 4px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.gw-refs { display: flex; flex-wrap: wrap; gap: 4px; margin-top: 8px; }
.gw-parents { font-size: 12px; margin-top: 8px; display: flex; gap: 6px; flex-wrap: wrap; align-items: center; }
.gw-link { color: var(--primary-bright); cursor: pointer; }
.gw-file { display: flex; align-items: center; gap: 6px; padding: 5px 6px; border-radius: 6px; cursor: pointer; font-size: 12px; }
.gw-file:hover { background: var(--bg-soft); }
.gw-file-path { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.gw-file-num { flex-shrink: 0; font-size: 11px; }
.gw-file-num .add { color: #3fb950; font-style: normal; }
.gw-file-num .del { color: #f85149; font-style: normal; }
.gw-actions { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 14px; }
.gw-actions .el-button { margin-left: 0; }
.gw-tip { font-size: 11.5px; margin-top: 10px; line-height: 1.6; }
.gw-sel-card { border: 1px solid var(--border); border-radius: 8px; padding: 10px; margin-bottom: 8px; }
.gw-order {
  width: 18px; height: 18px; border-radius: 50%;
  background: rgba(34, 211, 238, .15); border: 1px solid #22d3ee; color: #22d3ee;
  font-size: 11px; display: inline-flex; align-items: center; justify-content: center; margin-right: 6px;
}

/* 全屏模式：z-index 高于 topbar(100)、低于 Element Plus 弹层(2000+)，保证弹窗/消息在全屏之上 */
.gw.full {
  position: fixed; inset: 0; width: 100vw; height: 100vh; z-index: 1500;
  background: #05070f; padding: 16px; overflow: hidden; align-items: stretch;
}
/* 全屏动态深空背景：星云缓慢漂移 + 共用星空画布铺满整屏 */
.gw-space { position: absolute; inset: 0; z-index: 0; pointer-events: none; overflow: hidden; }
.gw-sky { position: absolute; inset: 0; width: 100%; height: 100%; }
.gw-nebula {
  position: absolute; inset: -14%;
  background:
    radial-gradient(ellipse 60% 45% at 18% 10%, rgba(99, 102, 241, .20), transparent 60%),
    radial-gradient(ellipse 50% 40% at 86% 28%, rgba(34, 211, 238, .12), transparent 60%),
    radial-gradient(ellipse 55% 50% at 60% 92%, rgba(168, 85, 247, .13), transparent 65%),
    radial-gradient(ellipse 40% 35% at 32% 58%, rgba(244, 114, 182, .07), transparent 60%);
}
/* 第二层星云反向漂移，与第一层错速形成纵深 */
.gw-nebula-b {
  background:
    radial-gradient(ellipse 45% 38% at 70% 72%, rgba(56, 189, 248, .10), transparent 62%),
    radial-gradient(ellipse 50% 42% at 25% 32%, rgba(129, 140, 248, .12), transparent 60%),
    radial-gradient(ellipse 35% 30% at 55% 12%, rgba(244, 114, 182, .06), transparent 60%);
}
@media (prefers-reduced-motion: no-preference) {
  .gw-nebula { animation: gwneb 46s ease-in-out infinite alternate; }
  .gw-nebula-b { animation: gwneb 61s ease-in-out infinite alternate-reverse; }
}
@keyframes gwneb {
  from { transform: translate3d(-3.5%, -2.5%, 0) scale(1.02); }
  to { transform: translate3d(3.5%, 2.5%, 0) scale(1.14); }
}
/* 内容浮在深空背景之上；星图画布撑满剩余高度并居中 */
.gw.full .gw-main, .gw.full .gw-panel { position: relative; z-index: 1; }
.gw.full .gw-main { display: flex; flex-direction: column; min-height: 0; }
.gw.full .gw-bar { flex: none; }
.gw.full :deep(.cg-shell) {
  flex: 1; min-height: 0; display: flex; flex-direction: column;
  margin-bottom: 0; background: transparent; box-shadow: none;
  border-color: rgba(28, 36, 54, .55);
}
.gw.full :deep(.cg-nebula), .gw.full :deep(.cg-sky) { display: none; }
.gw.full :deep(.cg-scroll) { flex: 1; min-height: 0; max-height: none; display: flex; }
.gw.full :deep(.cg-body) { margin: auto; }
.gw.full :deep(.cg-legend), .gw.full :deep(.cg-detail) { background: rgba(7, 10, 20, .42); }
/* 面板玻璃质感，透出深空背景 */
.gw.full .gw-panel {
  position: relative; top: 0; max-height: none; height: 100%;
  background: rgba(19, 23, 34, .68); backdrop-filter: blur(10px);
  border-color: rgba(31, 38, 51, .8);
}
</style>
