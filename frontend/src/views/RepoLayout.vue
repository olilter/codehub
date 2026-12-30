<template>
  <div v-loading="!repo && !loadError" class="page">
    <div v-if="loadError" class="card state-card">
      <h3>无法打开仓库</h3>
      <p class="muted">{{ loadError }}</p>
      <el-button type="primary" @click="router.push('/')">返回工作台</el-button>
    </div>
    <template v-if="repo">
      <div class="card repo-head">
        <div class="flex repo-head-row">
          <span class="repo-mark" aria-hidden="true"><el-icon :size="22"><FolderGit2 /></el-icon></span>
          <div class="repo-title">
            <h1>
              <router-link to="/" class="muted repo-crumb">仓库</router-link>
              <span class="muted repo-crumb"> / </span>
              {{ repo.ownerName }}/<b>{{ repo.name }}</b>
            </h1>
            <div v-if="repo.description" class="muted repo-desc">{{ repo.description }}</div>
          </div>
          <div class="spacer"></div>
          <el-tag :type="repo.visibility === 1 ? 'success' : 'info'" effect="light">{{ repo.visibility === 1 ? '公开' : '私有' }}</el-tag>
          <el-tag v-if="myRole" type="warning" effect="plain">{{ roleLabel[myRole] }}</el-tag>
          <el-popover placement="bottom" width="min(420px, calc(100vw - 24px))" trigger="click">
            <template #reference><el-button :icon="Link">克隆地址</el-button></template>
            <div class="muted clone-tip">使用平台账号密码认证：</div>
            <el-input :model-value="cloneUrl" readonly aria-label="克隆地址">
              <template #append><el-button @click="copy">复制</el-button></template>
            </el-input>
          </el-popover>
        </div>
      </div>

      <el-tabs v-model="activeTab" class="repo-tabs" @tab-change="onTab">
        <el-tab-pane name="code"><template #label><span class="tab-label"><el-icon><Folder /></el-icon>代码</span></template></el-tab-pane>
        <el-tab-pane name="commits"><template #label><span class="tab-label"><el-icon><History /></el-icon>提交</span></template></el-tab-pane>
        <el-tab-pane name="graph"><template #label><span class="tab-label"><el-icon><Orbit /></el-icon>提交图谱</span></template></el-tab-pane>
        <el-tab-pane name="branches"><template #label><span class="tab-label"><el-icon><GitBranch /></el-icon>分支/标签</span></template></el-tab-pane>
        <el-tab-pane name="prs">
          <template #label><span class="tab-label"><el-icon><GitPullRequest /></el-icon>合并请求 <el-badge v-if="openPrCount" :value="openPrCount" type="danger" /></span></template>
        </el-tab-pane>
        <el-tab-pane name="issues"><template #label><span class="tab-label"><el-icon><CircleDot /></el-icon>任务</span></template></el-tab-pane>
        <el-tab-pane name="members"><template #label><span class="tab-label"><el-icon><Users /></el-icon>成员</span></template></el-tab-pane>
        <el-tab-pane name="stats"><template #label><span class="tab-label"><el-icon><ChartLine /></el-icon>统计</span></template></el-tab-pane>
        <el-tab-pane v-if="canAdmin" name="logs"><template #label><span class="tab-label"><el-icon><ScrollText /></el-icon>日志</span></template></el-tab-pane>
        <el-tab-pane v-if="canAdmin" name="settings"><template #label><span class="tab-label"><el-icon><Settings /></el-icon>设置</span></template></el-tab-pane>
      </el-tabs>
      <router-view />
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, provide, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import Link from '~icons/lucide/link'
import Folder from '~icons/lucide/folder'
import FolderGit2 from '~icons/lucide/folder-git-2'
import History from '~icons/lucide/history'
import GitBranch from '~icons/lucide/git-branch'
import Orbit from '~icons/lucide/orbit'
import GitPullRequest from '~icons/lucide/git-pull-request'
import CircleDot from '~icons/lucide/circle-dot'
import Users from '~icons/lucide/users'
import ChartLine from '~icons/lucide/chart-line'
import ScrollText from '~icons/lucide/scroll-text'
import Settings from '~icons/lucide/settings'
import api from '../api'

const route = useRoute()
const router = useRouter()
const repo = ref(null)
const loadError = ref('')
const openPrCount = ref(0)
const activeTab = ref('code')
const roleLabel = { OWNER: '拥有者', ADMIN: '管理员', DEVELOPER: '开发者', GUEST: '访客' }
const levels = { GUEST: 1, DEVELOPER: 2, ADMIN: 3, OWNER: 4 }

const repoId = computed(() => Number(route.params.repoId))
const myRole = computed(() => repo.value?.myRole)
const canDevelop = computed(() => (levels[myRole.value] || 0) >= 2)
const canAdmin = computed(() => (levels[myRole.value] || 0) >= 3)
const cloneUrl = computed(() => repo.value ? `${location.origin}/git/${repo.value.ownerName}/${repo.value.name}.git` : '')

provide('repo', repo)
provide('repoId', repoId)
provide('myRole', myRole)
provide('canDevelop', canDevelop)
provide('canAdmin', canAdmin)
provide('reloadRepo', load)

function syncTab() {
  const seg = route.path.split('/')[3] || 'code'
  activeTab.value = seg === 'pr' || seg === 'issue' || seg === 'commit'
    ? ({ pr: 'prs', issue: 'issues', commit: 'commits' }[seg]) : seg
}

function onTab(name) {
  router.push(`/repo/${repoId.value}/${name}`)
}

async function load() {
  loadError.value = ''
  try {
    repo.value = await api.get(`/repos/${repoId.value}`)
  } catch (e) {
    repo.value = null
    loadError.value = e.message || '仓库不存在或无权访问'
    return
  }
  try {
    const prs = await api.get(`/repos/${repoId.value}/prs`, { params: { status: 'OPEN' } })
    const reviewing = await api.get(`/repos/${repoId.value}/prs`, { params: { status: 'REVIEWING' } })
    openPrCount.value = prs.length + reviewing.length
  } catch { /* 忽略 */ }
}

function copy() {
  navigator.clipboard.writeText(cloneUrl.value)
  ElMessage.success('已复制')
}

watch(() => route.params.repoId, () => { if (route.params.repoId) { load(); syncTab() } })
watch(() => route.path, syncTab)
onMounted(() => { load(); syncTab() })
</script>

<style scoped>
.repo-head { padding: 18px 20px; }
.repo-head-row { gap: 8px; }
.repo-mark {
  width: 46px; height: 46px; border-radius: var(--radius-xl); flex-shrink: 0;
  display: inline-flex; align-items: center; justify-content: center;
  background: rgba(var(--primary-rgb), .10); border: 1px solid rgba(var(--primary-bright-rgb), .16);
  color: var(--primary-bright);
}
.repo-title { min-width: 0; }
.repo-title h1 { margin: 0; font-size: 20px; font-weight: 400; letter-spacing: .2px; overflow-wrap: anywhere; }
.repo-crumb { font-size: 14px; font-weight: 400; }
.repo-desc { margin-top: 3px; }
.clone-tip { margin-bottom: 6px; }
.repo-tabs { margin-bottom: 14px; }
.repo-tabs :deep(.el-tabs__header) { margin-bottom: 0; }
.tab-label { display: inline-flex; align-items: center; gap: 5px; }
@media (max-width: 720px) {
  .repo-head { padding: 14px; }
  .repo-head-row { flex-wrap: wrap; row-gap: 8px; }
  .repo-title { flex: 1 1 calc(100% - 60px); }
  .repo-head-row .spacer { display: none; }
  .repo-tabs :deep(.el-tabs__item) { padding: 0 10px; font-size: 13px; }
  .repo-tabs :deep(.el-tabs__nav-prev), .repo-tabs :deep(.el-tabs__nav-next) { padding: 0 8px; }
}
</style>