<template>
  <div class="card">
    <div class="flex list-toolbar">
      <el-radio-group v-model="status" @change="load">
        <el-radio-button value="ALL">全部</el-radio-button>
        <el-radio-button value="OPEN">打开</el-radio-button>
        <el-radio-button value="REVIEWING">评审中</el-radio-button>
        <el-radio-button value="MERGED">已合并</el-radio-button>
        <el-radio-button value="REJECTED">已拒绝</el-radio-button>
        <el-radio-button value="CLOSED">已关闭</el-radio-button>
      </el-radio-group>
      <div class="spacer"></div>
      <router-link v-if="canDevelop" :to="`/repo/${repoId}/pr/new`">
        <el-button type="primary" size="small">发起合并请求</el-button>
      </router-link>
    </div>
    <el-table v-loading="loading" :data="prs" empty-text="暂无合并请求" class="row-link" @row-click="openRow">
      <el-table-column label="标题" min-width="220">
        <template #default="{ row }">
          <el-tag :type="statusTag(row.status)" size="small" class="pr-tag">{{ statusLabel[row.status] }}</el-tag>
          <router-link :to="`/repo/${repoId}/pr/${row.id}`" class="pr-link">#{{ row.number }} {{ row.title }}</router-link>
          <div class="muted mono pr-sub">{{ row.sourceBranch }} → {{ row.targetBranch }}</div>
          <div v-if="isMobile" class="muted pr-sub">
            {{ row.author?.nickname }} · {{ row.commentCount }} 评论 · <span :title="fmtTime(row.createdAt)">{{ timeAgo(row.createdAt) }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column v-if="!isMobile" label="发起人" width="110">
        <template #default="{ row }">{{ row.author?.nickname }}</template>
      </el-table-column>
      <el-table-column v-if="!isMobile" label="评论" prop="commentCount" width="70" />
      <el-table-column v-if="!isMobile" label="创建时间" width="160">
        <template #default="{ row }"><span class="muted" :title="fmtTime(row.createdAt)">{{ timeAgo(row.createdAt) }}</span></template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { inject, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import api from '../../api'
import { useIsMobile } from '../../utils/viewport'
import { fmtTime, timeAgo } from '../../utils/format'

const router = useRouter()
const repoId = inject('repoId')
const canDevelop = inject('canDevelop')
const isMobile = useIsMobile()
const prs = ref([])
const status = ref('ALL')
const loading = ref(false)
const statusLabel = { OPEN: '打开', REVIEWING: '评审中', MERGED: '已合并', REJECTED: '已拒绝', CLOSED: '已关闭' }

function statusTag(s) { return { OPEN: 'success', REVIEWING: 'warning', MERGED: 'primary', REJECTED: 'danger', CLOSED: 'info' }[s] || 'info' }
function openRow(row) { router.push(`/repo/${repoId.value}/pr/${row.id}`) }

async function load() {
  loading.value = true
  try {
    prs.value = await api.get(`/repos/${repoId.value}/prs`, { params: { status: status.value } })
  } catch { /* 拦截器已提示 */ } finally { loading.value = false }
}

onMounted(load)
</script>

<style scoped>
.list-toolbar { margin-bottom: 12px; flex-wrap: wrap; row-gap: 8px; }
.pr-tag { margin-right: 8px; }
.pr-link { font-weight: 600; }
.pr-sub { margin-top: 2px; }
</style>