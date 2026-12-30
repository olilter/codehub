<template>
  <div class="card">
    <div class="flex list-toolbar">
      <el-select v-model="curRef" class="ref-select" filterable aria-label="选择分支" @change="page = 1; load()">
        <el-option v-for="b in branches" :key="b.name" :label="b.name" :value="b.name" />
      </el-select>
      <div class="spacer"></div>
      <el-button size="small" :disabled="page <= 1" @click="page--; load()">上一页</el-button>
      <span class="muted">第 {{ page }} 页</span>
      <el-button size="small" :disabled="!hasMore" @click="page++; load()">下一页</el-button>
    </div>
    <el-table v-loading="loading" :data="commits" empty-text="暂无提交" class="row-link" @row-click="openRow">
      <el-table-column label="提交信息" min-width="220">
        <template #default="{ row }">
          <router-link :to="`/repo/${repoId}/commit/${row.sha}`" class="commit-link">{{ row.shortMessage }}</router-link>
          <div v-if="isMobile" class="muted commit-sub">
            {{ row.authorName }} · <span class="mono">{{ row.shortSha }}</span> ·
            <span :title="fmtTime(row.time)">{{ timeAgo(row.time) }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column v-if="!isMobile" label="作者" width="140">
        <template #default="{ row }">{{ row.authorName }}</template>
      </el-table-column>
      <el-table-column v-if="!isMobile" label="SHA" width="110">
        <template #default="{ row }"><span class="mono muted">{{ row.shortSha }}</span></template>
      </el-table-column>
      <el-table-column v-if="!isMobile" label="时间" width="170">
        <template #default="{ row }"><span class="muted" :title="fmtTime(row.time)">{{ timeAgo(row.time) }}</span></template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { inject, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import api from '../../api'
import { useIsMobile } from '../../utils/viewport'
import { fmtTime, timeAgo } from '../../utils/format'

const router = useRouter()
const repo = inject('repo')
const repoId = inject('repoId')
const isMobile = useIsMobile()
const curRef = ref('')
const branches = ref([])
const commits = ref([])
const page = ref(1)
const hasMore = ref(false)
const loading = ref(false)
const SIZE = 20

function openRow(row) { router.push(`/repo/${repoId.value}/commit/${row.sha}`) }

async function load() {
  loading.value = true
  try {
    const list = await api.get(`/repos/${repoId.value}/code/commits`, {
      params: { ref: curRef.value, page: page.value, size: SIZE }
    })
    hasMore.value = list.length > SIZE
    commits.value = list.slice(0, SIZE)
  } catch { /* 错误提示由 api 拦截器统一处理 */ } finally { loading.value = false }
}

watch(repo, r => { if (r && !curRef.value) { curRef.value = r.defaultBranch; load() } })
onMounted(async () => {
  try {
    branches.value = await api.get(`/repos/${repoId.value}/code/branches`)
  } catch { /* 拦截器已提示 */ }
  if (!curRef.value) curRef.value = repo.value?.defaultBranch || 'master'
  load()
})
</script>

<style scoped>
.list-toolbar { margin-bottom: 12px; flex-wrap: wrap; row-gap: 8px; }
.ref-select { width: 220px; }
.commit-link { font-weight: 600; }
.commit-sub { margin-top: 2px; }
@media (max-width: 520px) {
  .ref-select { width: 100%; }
  .list-toolbar .spacer { display: none; }
}
</style>