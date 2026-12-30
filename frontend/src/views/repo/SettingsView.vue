<template>
  <div v-if="repo && !canAdmin" class="card state-card">
    <h3>无权限</h3>
    <p class="muted">仅仓库管理员及以上可修改设置。</p>
  </div>
  <div v-else-if="repo" class="card settings-card">
    <h2 class="section-title settings-title">仓库设置</h2>
    <el-form label-width="100px">
      <el-form-item label="描述">
        <el-input v-model="form.description" type="textarea" :rows="2" />
      </el-form-item>
      <el-form-item label="可见性">
        <el-radio-group v-model="form.visibility">
          <el-radio :value="0">私有</el-radio>
          <el-radio :value="1">公开</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item label="默认分支">
        <el-select v-model="form.defaultBranch" style="width:240px" filterable aria-label="默认分支">
          <el-option v-for="b in branches" :key="b.name" :label="b.name" :value="b.name" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="save">保存设置</el-button>
      </el-form-item>
    </el-form>
    <el-divider />
    <div v-if="myRole === 'OWNER'" class="danger-zone">
      <h3 class="card-title danger-title">危险操作</h3>
      <p class="muted">删除仓库后列表不再展示（磁盘数据归档保留，可联系管理员恢复）。仅拥有者可操作。</p>
      <el-button type="danger" @click="del">删除仓库</el-button>
    </div>
  </div>
</template>

<script setup>
import { inject, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../../api'

const repo = inject('repo')
const repoId = inject('repoId')
const myRole = inject('myRole')
const canAdmin = inject('canAdmin')
const reloadRepo = inject('reloadRepo')
const router = useRouter()
const branches = ref([])
const form = reactive({ description: '', visibility: 0, defaultBranch: '' })

function sync() {
  if (!repo.value) return
  form.description = repo.value.description || ''
  form.visibility = repo.value.visibility
  form.defaultBranch = repo.value.defaultBranch
}

async function save() {
  await api.put(`/repos/${repoId.value}`, form)
  ElMessage.success('已保存')
  reloadRepo()
}

async function del() {
  try {
    await ElMessageBox.confirm(`确认删除仓库 ${repo.value.name}？`, '危险操作', { type: 'error', confirmButtonText: '确认删除' })
  } catch { return }
  await api.delete(`/repos/${repoId.value}`)
  ElMessage.success('已删除')
  router.push('/')
}

watch(repo, sync)
onMounted(async () => {
  sync()
  try {
    branches.value = await api.get(`/repos/${repoId.value}/code/branches`)
  } catch { /* 拦截器已提示 */ }
})
</script>

<style scoped>
.settings-card { max-width: 640px; }
.settings-title { margin-bottom: 16px; }
.danger-zone { border: 1px solid rgba(var(--danger-rgb), .35); border-radius: var(--radius-md); padding: 16px; }
.danger-title { color: var(--danger-bright); margin-bottom: 8px; }
</style>