<template>
  <div class="page dashboard-page">
    <header v-if="store.loggedIn" class="masthead">
      <div class="masthead-main">
        <div class="eyebrow">{{ todayLabel }} <span class="eyebrow-sep">/</span> WORKSPACE</div>
        <h1>你好，{{ store.user?.nickname }}<span class="h1-dot">.</span></h1>
        <p class="lede">欢迎回到 CodeHub，继续推进你的小组项目。</p>
      </div>
      <div class="masthead-actions">
        <router-link to="/repos/new"><el-button type="primary" :icon="Plus">新建仓库</el-button></router-link>
        <router-link to="/coach"><el-button :icon="GraduationCap">问 Git 教练</el-button></router-link>
      </div>
    </header>
    <header v-else class="masthead">
      <div class="masthead-main">
        <div class="eyebrow">PUBLIC REPOSITORIES</div>
        <h1>公开仓库<span class="h1-dot">.</span></h1>
        <p class="lede">浏览公开的小组项目，登录后可以创建仓库并参与评审。</p>
      </div>
      <div class="masthead-actions">
        <router-link to="/login"><el-button type="primary">登录</el-button></router-link>
      </div>
    </header>

    <div class="home-grid" :class="{ 'home-grid-guest': !store.loggedIn }">
      <section class="repos-col" aria-label="仓库列表">
        <div class="repos-head">
          <div class="repos-title-group">
            <div class="eyebrow">REPOSITORIES</div>
            <h2>仓库 <span class="repo-count mono">{{ shownRepos.length }}</span></h2>
          </div>
          <el-input v-model="keyword" class="repo-search" placeholder="搜索仓库名…" aria-label="搜索仓库" clearable :prefix-icon="Search" />
        </div>

        <div v-loading="loading" class="repo-panel">
          <el-empty v-if="!loading && !shownRepos.length" :description="keyword ? '没有匹配的仓库' : '暂无仓库，点击右上角新建一个吧'" />
          <div v-else class="repo-list">
            <div
              v-for="r in shownRepos"
              :key="r.id"
              class="repo-row"
              tabindex="0"
              role="link"
              @click="openRepo(r)"
              @keydown.enter="openRepo(r)"
              @keydown.space.prevent="openRepo(r)"
            >
              <span class="repo-mark" aria-hidden="true"><el-icon :size="17"><FolderGit2 /></el-icon></span>
              <div class="repo-main">
                <div class="repo-title-line">
                  <span class="repo-name mono">{{ r.ownerName }}/{{ r.name }}</span>
                  <el-tag :type="r.visibility === 1 ? 'success' : 'info'" size="small" effect="plain">
                    {{ r.visibility === 1 ? '公开' : '私有' }}
                  </el-tag>
                </div>
                <div class="repo-desc">{{ r.description || '暂无描述' }}</div>
              </div>
              <div class="repo-side">
                <el-tag v-if="r.myRole" size="small" type="warning" effect="plain">{{ roleLabel[r.myRole] }}</el-tag>
                <span class="repo-stat" :title="`${r.memberCount} 位成员`"><el-icon><Users /></el-icon>{{ r.memberCount }}</span>
                <span class="repo-stat repo-updated" :title="fmtTime(r.updatedAt)">{{ timeAgo(r.updatedAt) || '-' }}</span>
                <ChevronRight class="row-arrow" :size="16" />
              </div>
            </div>
          </div>
        </div>
      </section>

      <aside v-if="store.loggedIn" class="rail">
        <section class="card rail-card overview-card" aria-label="工作概览">
          <div class="rail-head">
            <div class="eyebrow">OVERVIEW</div>
            <h3>概览</h3>
          </div>
          <div class="metrics">
            <div v-for="s in statItems" :key="s.label" class="metric">
              <div class="metric-num">{{ s.value }}</div>
              <div class="metric-label">{{ s.label }}</div>
            </div>
          </div>
        </section>

        <Transition name="banner">
          <section v-if="showGuideBanner" class="card rail-card path-card" aria-label="新手路径">
            <div class="rail-head path-head">
              <div>
                <div class="eyebrow">START HERE</div>
                <h3>第一次用 CodeHub？</h3>
              </div>
              <button class="dismiss-btn" type="button" @click="dismissGuide">不再显示</button>
            </div>
            <div class="path-list">
              <router-link to="/guide" class="path-item">
                <span class="path-no mono">01</span>
                <span class="path-text"><b>看懂仓库与 PR</b><small>3 分钟动画指引，附可复制命令</small></span>
                <ChevronRight class="path-arrow" :size="15" />
              </router-link>
              <router-link to="/coach" class="path-item">
                <span class="path-no mono">02</span>
                <span class="path-text"><b>问 Git 教练</b><small>卡住了？让教练一步步带你做</small></span>
                <ChevronRight class="path-arrow" :size="15" />
              </router-link>
              <router-link to="/repos/new" class="path-item">
                <span class="path-no mono">03</span>
                <span class="path-text"><b>建一个小组仓库</b><small>初始化 README，邀请 3~5 位同学</small></span>
                <ChevronRight class="path-arrow" :size="15" />
              </router-link>
            </div>
          </section>
        </Transition>
      </aside>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import Search from '~icons/lucide/search'
import Users from '~icons/lucide/users'
import FolderGit2 from '~icons/lucide/folder-git-2'
import Plus from '~icons/lucide/plus'
import GraduationCap from '~icons/lucide/graduation-cap'
import ChevronRight from '~icons/lucide/chevron-right'
import api from '../api'
import { useUserStore } from '../stores/user'
import { fmtTime, timeAgo } from '../utils/format'

const store = useUserStore()
const router = useRouter()
const repos = ref([])
const dash = ref(null)
const keyword = ref('')
const loading = ref(false)
const roleLabel = { OWNER: '拥有者', ADMIN: '管理员', DEVELOPER: '开发者', GUEST: '访客' }

const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']
const now = new Date()
const todayLabel = `${now.getMonth() + 1}月${now.getDate()}日 · ${weekdays[now.getDay()]}`

const showGuideBanner = ref(localStorage.getItem('codehub_guide_dismissed') !== '1')
function dismissGuide() {
  showGuideBanner.value = false
  localStorage.setItem('codehub_guide_dismissed', '1')
}

const statItems = computed(() => {
  const d = dash.value || {}
  return [
    { label: '我的仓库', value: d.myRepoCount ?? '—' },
    { label: '进行中 PR', value: d.openPrCount ?? '—' },
    { label: '我发起的 PR', value: d.myOpenPrCount ?? '—' },
    { label: '指派给我的任务', value: d.assignedIssueCount ?? '—' }
  ]
})

function openRepo(r) {
  router.push(`/repo/${r.id}`)
}

// 即时过滤已加载列表，无需回车、零后端请求
const shownRepos = computed(() => {
  const k = keyword.value.trim().toLowerCase()
  if (!k) return repos.value
  return repos.value.filter(r => `${r.ownerName}/${r.name}`.toLowerCase().includes(k))
})

async function load() {
  loading.value = true
  try {
    repos.value = await api.get('/repos')
  } catch { /* 错误提示由 api 拦截器统一处理 */ } finally { loading.value = false }
}

onMounted(async () => {
  load()
  if (store.loggedIn) {
    try { dash.value = await api.get('/dashboard') } catch { /* 忽略 */ }
  }
})
</script>

<style scoped>
.dashboard-page { padding-top: var(--space-7); }

/* 编辑式报头 */
.masthead {
  display: flex; align-items: flex-end; justify-content: space-between; gap: var(--space-6); flex-wrap: wrap;
  padding-bottom: var(--space-6); margin-bottom: var(--space-6); border-bottom: 1px solid var(--border);
}
.masthead-main { min-width: 0; }
.eyebrow {
  font-family: var(--font-mono); font-size: var(--text-2xs); letter-spacing: .14em; text-transform: uppercase;
  color: var(--muted);
}
.eyebrow-sep { color: var(--border-bright); margin: 0 var(--space-1); }
.masthead h1 {
  margin: var(--space-3) 0 var(--space-2); font-size: var(--text-4xl); line-height: 1.1; font-weight: 700;
  letter-spacing: -.8px; color: var(--text);
}
.h1-dot { color: var(--primary); }
.lede { margin: 0; color: var(--muted); font-size: var(--text-md); max-width: 46ch; }
.masthead-actions { display: flex; align-items: center; gap: var(--space-2); flex-wrap: wrap; }

/* 主列 + 侧栏 */
.home-grid {
  display: grid; grid-template-columns: minmax(0, 1fr) 288px; gap: var(--space-6); align-items: start;
}
.home-grid-guest { grid-template-columns: minmax(0, 1fr); max-width: 880px; }

/* 仓库索引 */
.repos-head {
  display: flex; align-items: flex-end; justify-content: space-between; gap: var(--space-3); flex-wrap: wrap;
  margin-bottom: var(--space-3);
}
.repos-title-group h2 {
  margin: 6px 0 0; font-size: var(--text-xl); letter-spacing: .1px;
  display: flex; align-items: center; gap: var(--space-2);
}
.repo-count {
  font-size: var(--text-xs); font-weight: 500; color: var(--muted);
  background: var(--bg-soft); border: 1px solid var(--border);
  padding: 1px 7px; border-radius: var(--radius-sm);
}
.repo-search { width: 240px; }
.repo-panel {
  background: var(--card); border: 1px solid var(--border); border-radius: var(--radius);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .04), 0 1px 2px rgba(0, 0, 0, .35);
  overflow: hidden; min-height: 84px;
}
.repo-list { display: flex; flex-direction: column; }
.repo-row {
  display: flex; align-items: center; gap: var(--space-3);
  padding: var(--space-3) var(--space-4); border-top: 1px solid var(--border);
  cursor: pointer; transition: background-color 150ms ease;
}
.repo-row:first-child { border-top: none; }
.repo-row:active { background: var(--bg-soft); }
.repo-row:focus-visible { outline-offset: -2px; }
.repo-main { min-width: 0; flex: 1; }
.repo-mark {
  width: 34px; height: 34px; border-radius: var(--radius-md); flex-shrink: 0;
  display: inline-flex; align-items: center; justify-content: center;
  background: rgba(var(--primary-rgb), .10); border: 1px solid rgba(var(--primary-bright-rgb), .16);
  color: var(--primary-bright);
}
.repo-title-line { display: flex; align-items: center; gap: var(--space-2); min-width: 0; }
.repo-name {
  font-size: var(--text-sm); font-weight: 600; color: var(--text);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  transition: color 150ms ease;
}
.repo-title-line .el-tag { flex-shrink: 0; }
.repo-desc {
  margin-top: var(--space-1); font-size: var(--text-xs); color: var(--muted);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.repo-side {
  display: flex; align-items: center; gap: var(--space-3); flex-shrink: 0;
  font-size: var(--text-xs); color: var(--muted);
}
.repo-stat {
  display: inline-flex; align-items: center; gap: var(--space-1);
  font-variant-numeric: tabular-nums; white-space: nowrap;
}
.repo-updated { min-width: 64px; text-align: right; }
.row-arrow {
  color: var(--border-bright); flex-shrink: 0;
  transition: transform 160ms var(--ease-out), color 150ms ease;
}
@media (hover: hover) and (pointer: fine) {
  .repo-row:hover { background: var(--card-hover); }
  .repo-row:hover .repo-name { color: var(--primary-bright); }
  .repo-row:hover .row-arrow { transform: translateX(2px); color: var(--primary-bright); }
}

/* 侧栏：概览 + 新手路径 */
.rail { display: flex; flex-direction: column; gap: var(--space-4); position: sticky; top: 72px; }
.rail-card { margin-bottom: 0; padding: var(--space-4); }
.rail-head h3 { margin: 6px 0 0; font-size: var(--text-lg); font-weight: 600; letter-spacing: .1px; }
.overview-card .rail-head { margin-bottom: var(--space-3); }
.metrics { display: grid; grid-template-columns: 1fr 1fr; border-top: 1px solid var(--border); }
.metric { padding: var(--space-3) 0 var(--space-2); min-width: 0; }
.metric:nth-child(even) { padding-left: var(--space-3); border-left: 1px solid var(--border); }
.metric:nth-child(n+3) { border-top: 1px solid var(--border); }
.metric-num {
  font-size: var(--text-3xl); font-weight: 700; line-height: 1.1; color: var(--text);
  font-variant-numeric: tabular-nums; letter-spacing: -.5px;
}
.metric-label { margin-top: var(--space-1); font-size: var(--text-xs); color: var(--muted); }

.path-head {
  display: flex; align-items: flex-start; justify-content: space-between; gap: var(--space-2); margin-bottom: var(--space-3);
}
.dismiss-btn {
  background: none; border: none; padding: 2px 0; font-family: inherit;
  color: var(--muted); font-size: var(--text-xs); cursor: pointer; white-space: nowrap;
  transition: color 150ms ease;
}
.dismiss-btn:hover { color: var(--text); }
.path-list { display: flex; flex-direction: column; border-top: 1px solid var(--border); }
.path-item {
  display: flex; align-items: center; gap: var(--space-3); padding: var(--space-3) 0;
  border-bottom: 1px solid var(--border); color: var(--text);
}
.path-item:last-child { border-bottom: none; padding-bottom: 2px; }
.path-no { font-size: var(--text-2xs); color: var(--primary); letter-spacing: .04em; flex-shrink: 0; }
.path-text { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 2px; }
.path-text b { font-size: var(--text-sm); font-weight: 600; color: var(--text); transition: color 150ms ease; }
.path-text small { font-size: var(--text-xs); color: var(--muted); line-height: 1.5; }
.path-arrow {
  color: var(--border-bright); flex-shrink: 0;
  transition: transform 160ms var(--ease-out), color 150ms ease;
}
@media (hover: hover) and (pointer: fine) {
  .path-item:hover .path-text b { color: var(--primary-bright); }
  .path-item:hover .path-arrow { transform: translateX(2px); color: var(--primary-bright); }
}

.banner-leave-active { transition: opacity 140ms ease, transform 140ms var(--ease-out); }
.banner-leave-to { opacity: 0; transform: translateY(-4px); }

@media (max-width: 900px) {
  .home-grid { grid-template-columns: minmax(0, 1fr); }
  .rail { position: static; }
  .home-grid-guest { max-width: none; }
}
@media (max-width: 640px) {
  .dashboard-page { padding-top: var(--space-6); }
  .masthead { align-items: flex-start; padding-bottom: var(--space-5); margin-bottom: var(--space-5); }
  .masthead h1 { font-size: var(--text-3xl); }
  .repo-row { flex-wrap: wrap; row-gap: var(--space-2); }
  .repo-side { width: 100%; padding-left: 46px; }
  .repo-search { width: 100%; }
  .repos-head { align-items: flex-start; }
}
@media (prefers-reduced-motion: reduce) {
  .row-arrow, .path-arrow { transition: color 150ms ease; }
  .repo-row:hover .row-arrow, .path-item:hover .path-arrow { transform: none; }
  .banner-leave-active { transition: opacity 140ms ease; }
  .banner-leave-to { transform: none; }
}
</style>
