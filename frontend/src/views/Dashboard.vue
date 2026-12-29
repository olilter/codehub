<template>
  <div class="page">
    <template v-if="store.loggedIn">
      <div class="page-head">
        <Avatar :name="store.user?.nickname" :size="44" />
        <div class="head-text">
          <h1>你好，{{ store.user?.nickname }}</h1>
          <div class="muted">欢迎回到 CodeHub 工作台</div>
        </div>
      </div>

      <div v-if="showGuideBanner" class="guide-banner">
        <div class="gb-icon"><el-icon :size="22"><Sparkles /></el-icon></div>
        <div class="gb-body">
          <b>第一次用 CodeHub 或 Git？</b>
          <div class="muted">新手指引用动画讲明白仓库、分支和 PR，3 分钟看懂，附可复制的操作命令。</div>
        </div>
        <div class="spacer"></div>
        <router-link to="/guide"><el-button type="primary" size="small">打开新手指引</el-button></router-link>
        <el-button size="small" text @click="dismissGuide">我已了解</el-button>
      </div>

      <div v-if="dash" class="stat-strip">
        <div v-for="s in statItems" :key="s.label" class="stat-item">
          <div class="stat-icon" :class="s.iconClass"><el-icon><component :is="s.icon" /></el-icon></div>
          <div class="stat-body">
            <div class="stat-num">{{ s.value }}</div>
            <div class="stat-label">{{ s.label }}</div>
          </div>
        </div>
      </div>
    </template>

    <div class="repo-toolbar">
      <h2>仓库列表</h2>
      <span class="muted">{{ shownRepos.length }} 个仓库</span>
      <div class="spacer"></div>
      <el-input v-model="keyword" class="repo-search" placeholder="搜索仓库名…" aria-label="搜索仓库" clearable :prefix-icon="Search" />
    </div>

    <div v-loading="loading">
      <el-empty v-if="!shownRepos.length && !loading" :description="keyword ? '没有匹配的仓库' : '暂无仓库，点击右上角新建一个吧'" />
      <div class="repo-grid">
        <div v-for="r in shownRepos" :key="r.id" class="repo-card" @click="$router.push(`/repo/${r.id}`)">
          <div class="flex">
            <Avatar :name="r.ownerName" :size="34" />
            <div class="repo-card-id">
              <div class="repo-name">{{ r.ownerName }}/{{ r.name }}</div>
              <div class="muted repo-owner">{{ r.ownerNickname }}</div>
            </div>
            <div class="spacer"></div>
            <el-tag :type="r.visibility === 1 ? 'success' : 'info'" size="small" effect="light">
              {{ r.visibility === 1 ? '公开' : '私有' }}
            </el-tag>
          </div>
          <div class="repo-desc">{{ r.description || '暂无描述' }}</div>
          <div class="repo-meta">
            <el-tag v-if="r.myRole" size="small" type="warning" effect="plain">{{ roleLabel[r.myRole] }}</el-tag>
            <span class="flex repo-members"><el-icon><Users /></el-icon>{{ r.memberCount }} 成员</span>
            <div class="spacer"></div>
            <span :title="fmtTime(r.updatedAt)">更新于 {{ timeAgo(r.updatedAt) || '-' }}</span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import Search from '~icons/lucide/search'
import Users from '~icons/lucide/users'
import FolderGit2 from '~icons/lucide/folder-git-2'
import GitPullRequest from '~icons/lucide/git-pull-request'
import GitPullRequestCreate from '~icons/lucide/git-pull-request-create'
import ListTodo from '~icons/lucide/list-todo'
import Sparkles from '~icons/lucide/sparkles'
import api from '../api'
import { useUserStore } from '../stores/user'
import Avatar from '../components/Avatar.vue'
import { fmtTime, timeAgo } from '../utils/format'

const store = useUserStore()
const repos = ref([])
const dash = ref(null)
const keyword = ref('')
const loading = ref(false)
const roleLabel = { OWNER: '拥有者', ADMIN: '管理员', DEVELOPER: '开发者', GUEST: '访客' }

const showGuideBanner = ref(localStorage.getItem('codehub_guide_dismissed') !== '1')
function dismissGuide() {
  showGuideBanner.value = false
  localStorage.setItem('codehub_guide_dismissed', '1')
}

const statItems = computed(() => dash.value ? [
  { label: '我的仓库', value: dash.value.myRepoCount, icon: FolderGit2, iconClass: 'stat-icon-indigo' },
  { label: '进行中 PR', value: dash.value.openPrCount, icon: GitPullRequest, iconClass: 'stat-icon-green' },
  { label: '我发起的 PR', value: dash.value.myOpenPrCount, icon: GitPullRequestCreate, iconClass: 'stat-icon-cyan' },
  { label: '指派给我的任务', value: dash.value.assignedIssueCount, icon: ListTodo, iconClass: 'stat-icon-orange' }
] : [])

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
  } finally { loading.value = false }
}

onMounted(async () => {
  load()
  if (store.loggedIn) {
    try { dash.value = await api.get('/dashboard') } catch { /* 忽略 */ }
  }
})
</script>

<style scoped>
.head-text { min-width: 0; }
.guide-banner {
  display: flex; align-items: center; gap: 14px; flex-wrap: wrap;
  border: 1px solid transparent; border-radius: var(--radius);
  padding: 14px 18px; margin-bottom: 18px;
  background: linear-gradient(180deg, #171c2a, #12161f) padding-box, var(--gradient) border-box;
}
.gb-icon {
  width: 42px; height: 42px; border-radius: 10px; flex-shrink: 0;
  display: flex; align-items: center; justify-content: center;
  background: rgba(99, 102, 241, .15); color: var(--primary-bright);
}
.gb-body { min-width: 0; }
.stat-body { min-width: 0; }
.stat-icon-indigo { background: rgba(99, 102, 241, .15); color: #818cf8; }
.stat-icon-green { background: rgba(34, 197, 94, .15); color: #4ade80; }
.stat-icon-cyan { background: rgba(34, 211, 238, .15); color: #22d3ee; }
.stat-icon-orange { background: rgba(251, 146, 60, .15); color: #fb923c; }
.repo-toolbar { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin-bottom: 14px; }
.repo-toolbar h2 { margin: 0; font-size: 18px; white-space: nowrap; }
.repo-search { width: 240px; }
.repo-card-id { min-width: 0; }
.repo-owner { font-size: 12px; }
.repo-members { gap: 4px; }
@media (max-width: 520px) {
  .repo-search { width: 100%; }
  .repo-toolbar { row-gap: 6px; }
  .repo-toolbar .spacer { display: none; }
}
</style>