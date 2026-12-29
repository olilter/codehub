<template>
  <div class="card" style="text-align:center;padding:32px" v-if="!canAdmin">
    <h3 style="margin-top:0">无权限</h3>
    <p class="muted">仅仓库管理员及以上可查看操作日志。</p>
  </div>
  <div class="card" v-else>
    <h3 style="margin-top:0">操作日志</h3>
    <el-table :data="logs" v-loading="loading" empty-text="暂无日志">
      <el-table-column label="操作" width="160">
        <template #default="{ row }"><el-tag size="small" effect="plain" :title="row.action">{{ actionLabel[row.action] || row.action }}</el-tag></template>
      </el-table-column>
      <el-table-column label="用户" width="120">
        <template #default="{ row }">{{ row.username || '-' }}</template>
      </el-table-column>
      <el-table-column label="详情" min-width="300">
        <template #default="{ row }"><span class="muted mono" style="font-size:12px">{{ row.detail }}</span></template>
      </el-table-column>
      <el-table-column label="IP" prop="ip" width="130" />
      <el-table-column label="时间" width="170">
        <template #default="{ row }"><span class="muted" :title="fmtTime(row.createdAt)">{{ timeAgo(row.createdAt) }}</span></template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { inject, onMounted, ref } from 'vue'
import api from '../../api'
import { fmtTime, timeAgo } from '../../utils/format'

const repoId = inject('repoId')
const canAdmin = inject('canAdmin')
const logs = ref([])
const loading = ref(false)

// 与后端 @OpLog 注解的 action 一一对应，未知码原样展示
const actionLabel = {
  CREATE_REPO: '创建仓库', UPDATE_REPO: '更新设置', DELETE_REPO: '删除仓库',
  ADD_MEMBER: '添加成员', UPDATE_MEMBER: '变更成员角色', REMOVE_MEMBER: '移除成员',
  CREATE_ISSUE: '创建任务', ISSUE_COMMENT: '任务评论', ASSIGN_ISSUE: '指派任务', ISSUE_STATUS: '变更任务状态',
  CREATE_PR: '发起PR', PR_COMMENT: 'PR评论', PR_REVIEW: '提交审核', MERGE_PR: '合并PR',
  CLOSE_PR: '关闭PR', REOPEN_PR: '重新打开PR',
  DELETE_PR_COMMENT: '删除PR评论', DELETE_ISSUE_COMMENT: '删除任务评论',
  AI_REVIEW: 'AI初审', PR_AI_REVIEWED: 'AI初审完成',
  WEB_COMMIT: '网页提交', CREATE_BRANCH: '新建分支', DELETE_BRANCH: '删除分支',
  CREATE_TAG: '新建标签', DELETE_TAG: '删除标签'
}

onMounted(async () => {
  loading.value = true
  try { logs.value = await api.get(`/repos/${repoId.value}/logs`) } finally { loading.value = false }
})
</script>