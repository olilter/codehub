<template>
  <div class="page">
    <template v-if="store.loggedIn">
      <div class="page-head">
        <Avatar :name="store.user?.nickname" :size="44" />
        <div>
          <h2>你好，{{ store.user?.nickname }}</h2>
          <div class="muted">欢迎回到 CodeHub 工作台</div>
        </div>
        <div class="spacer"></div>
        <router-link to="/repos/new"><el-button type="primary" :icon="Plus">新建仓库</el-button></router-link>
      </div>

      <div v-if="showGuideBanner" class="guide-banner">
        <div class="gb-icon"><el-icon :size="22"><Sparkles /></el-icon></div>
        <div style="min-width:0">
          <b>第一次用 CodeHub 或 Git？</b>
          <div class="muted">新手指引用动画讲明白仓库、分支和 PR，3 分钟看懂，附可复制的操作命令。</div>
        </div>
        <div class="spacer"></div>
        <router-link to="/guide"><el-button type="primary" size="small">打开新手指引</el-button></router-link>
        <el-button size="small" text @click="dismissGuide">我已了解</el-button>
      </div>

      <div v-if="dash" class="stat-strip">
        <div v-for="s in statItems" :key="s.label" class="stat-item">
          <div class="stat-icon" :style="{ background: s.bg, color: s.color }"><el-icon><component :is="s.icon" /></el-icon></div>
          <div style="min-width:0">
            <div class="stat-num">{{ s.value }}</div>
            <div class="stat-label">{{ s.label }}</div>
          </div>
        </div>
      </div>
    </template>

    <div class="flex" style="margin-bottom:14px">
      <h3 style="margin:0">仓库列表</h3>
      <span class="muted">{{ shownRepos.length }} 个仓库</span>
      <div class="spacer"></div>
      <el-input v-model="keyword" placeholder="搜索仓库名…" style="width:240px" clearable :prefix-icon="Search" />
    </div>

    <div v-loading="loading">
      <el-empty v-if="!shownRepos.length && !loading" :description="keyword ? '没有匹配的仓库' : '暂无仓库，点击右上角新建一个吧'" />
      <div class="repo-grid">
        <div v-for="r in shownRepos" :key="r.id" class="repo-card" @click="$router.push(`/repo/${r.id}`)">
          <div class="flex">
            <Avatar :name="r.ownerName" :size="34" />
            <div style="min-width:0">
              <div class="repo-name">{{ r.ownerName }}/{{ r.name }}</div>
              <div class="muted" style="font-size:12px">{{ r.ownerNickname }}</div>
            </div>
            <div class="spacer"></div>
            <el-tag :type="r.visibility === 1 ? 'success' : 'info'" size="small" effect="light">
              {{ r.visibility === 1 ? '公开' : '私有' }}
            </el-tag>
          </div>
          <div class="repo-desc">{{ r.description || '暂无描述' }}</div>
          <div class="repo-meta">
            <el-tag v-if="r.myRole" size="small" type="warning" effect="plain">{{ roleLabel[r.myRole] }}</el-tag>
            <span class="flex" style="gap:4px"><el-icon><Users /></el-icon>{{ r.memberCount }} 成员</span>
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
import Plus from '~icons/lucide/plus'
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
  { label: '我的仓库', value: dash.value.myRepoCount, icon: FolderGit2, bg: 'rgba(99,102,241,.15)', color: '#818cf8' },
  { label: '进行中 PR', value: dash.value.openPrCount, icon: GitPullRequest, bg: 'rgba(34,197,94,.15)', color: '#4ade80' },
  { label: '我发起的 PR', value: dash.value.myOpenPrCount, icon: GitPullRequestCreate, bg: 'rgba(34,211,238,.15)', color: '#22d3ee' },
  { label: '指派给我的任务', value: dash.value.assignedIssueCount, icon: ListTodo, bg: 'rgba(251,146,60,.15)', color: '#fb923c' }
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
</style>