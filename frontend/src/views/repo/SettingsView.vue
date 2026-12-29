<template>
  <div class="card" style="max-width:640px;text-align:center;padding:32px" v-if="repo && !canAdmin">
    <h3 style="margin-top:0">无权限</h3>
    <p class="muted">仅仓库管理员及以上可修改设置。</p>
  </div>
  <div class="card" style="max-width:640px" v-else-if="repo">
    <h3 style="margin-top:0">仓库设置</h3>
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
        <el-select v-model="form.defaultBranch" style="width:240px" filterable>
          <el-option v-for="b in branches" :key="b.name" :label="b.name" :value="b.name" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="save">保存设置</el-button>
      </el-form-item>
    </el-form>
    <el-divider />
    <div class="danger-zone" v-if="myRole === 'OWNER'">
      <h4 style="margin-top:0;color:#f85149">危险操作</h4>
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
  branches.value = await api.get(`/repos/${repoId.value}/code/branches`)
})
</script>

<style scoped>
.danger-zone { border: 1px solid rgba(248, 81, 73, .35); border-radius: 8px; padding: 16px; }
</style>