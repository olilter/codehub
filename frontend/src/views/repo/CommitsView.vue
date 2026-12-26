<template>
  <div class="card">
    <div class="flex" style="margin-bottom:12px">
      <el-select v-model="curRef" style="width:220px" filterable @change="page = 1; load()">
        <el-option v-for="b in branches" :key="b.name" :label="b.name" :value="b.name" />
      </el-select>
      <div class="spacer"></div>
      <el-button size="small" :disabled="page <= 1" @click="page--; load()">上一页</el-button>
      <span class="muted">第 {{ page }} 页</span>
      <el-button size="small" :disabled="!hasMore" @click="page++; load()">下一页</el-button>
    </div>
    <el-table :data="commits" v-loading="loading" empty-text="暂无提交" class="row-link" @row-click="openRow">
      <el-table-column label="提交信息" min-width="320">
        <template #default="{ row }">
          <router-link :to="`/repo/${repoId}/commit/${row.sha}`" style="font-weight:600">{{ row.shortMessage }}</router-link>
        </template>
      </el-table-column>
      <el-table-column label="作者" width="140">
        <template #default="{ row }">{{ row.authorName }}</template>
      </el-table-column>
      <el-table-column label="SHA" width="110">
        <template #default="{ row }"><span class="mono muted">{{ row.shortSha }}</span></template>
      </el-table-column>
      <el-table-column label="时间" width="170">
        <template #default="{ row }"><span class="muted" :title="fmtTime(row.time)">{{ timeAgo(row.time) }}</span></template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { inject, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import api from '../../api'
import { fmtTime, timeAgo } from '../../utils/format'

const router = useRouter()
const repo = inject('repo')
const repoId = inject('repoId')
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
  } finally { loading.value = false }
}

watch(repo, r => { if (r && !curRef.value) { curRef.value = r.defaultBranch; load() } })
onMounted(async () => {
  branches.value = await api.get(`/repos/${repoId.value}/code/branches`)
  if (!curRef.value) curRef.value = repo.value?.defaultBranch || 'master'
  load()
})
</script>