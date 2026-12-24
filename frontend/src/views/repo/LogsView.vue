<template>
  <div class="card">
    <h3 style="margin-top:0">操作日志</h3>
    <el-table :data="logs" v-loading="loading" empty-text="暂无日志">
      <el-table-column label="操作" width="160">
        <template #default="{ row }"><el-tag size="small" effect="plain">{{ row.action }}</el-tag></template>
      </el-table-column>
      <el-table-column label="用户" width="120">
        <template #default="{ row }">{{ row.username || '-' }}</template>
      </el-table-column>
      <el-table-column label="详情" min-width="300">
        <template #default="{ row }"><span class="muted mono" style="font-size:12px">{{ row.detail }}</span></template>
      </el-table-column>
      <el-table-column label="IP" prop="ip" width="130" />
      <el-table-column label="时间" width="170">
        <template #default="{ row }"><span class="muted">{{ fmt(row.createdAt) }}</span></template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { inject, onMounted, ref } from 'vue'
import api from '../../api'

const repoId = inject('repoId')
const logs = ref([])
const loading = ref(false)

function fmt(t) { return t ? t.replace('T', ' ').slice(0, 19) : '' }

onMounted(async () => {
  loading.value = true
  try { logs.value = await api.get(`/repos/${repoId.value}/logs`) } finally { loading.value = false }
})
</script>