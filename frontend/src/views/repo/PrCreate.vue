<template>
  <div class="card" style="max-width:760px">
    <div class="flex" style="margin-bottom:14px">
      <h2 class="section-title">发起合并请求</h2>
      <div class="spacer"></div>
      <router-link to="/guide#pr" class="muted" style="font-size:12.5px">什么是 PR？看可视化指引 →</router-link>
    </div>
    <el-form :model="form" label-width="90px">
      <el-form-item label="分支选择">
        <div style="width:100%">
          <div class="flex">
            <el-select v-model="form.targetBranch" style="flex:1" filterable placeholder="目标分支" aria-label="目标分支">
              <el-option v-for="b in branches" :key="b.name" :label="b.name" :value="b.name" />
            </el-select>
            <span>←</span>
            <el-select v-model="form.sourceBranch" style="flex:1" filterable placeholder="源分支" aria-label="源分支">
              <el-option v-for="b in branches" :key="b.name" :label="b.name" :value="b.name" />
            </el-select>
          </div>
          <div v-if="sameBranch" class="muted" style="margin-top:6px">源分支与目标分支相同，请选择两个不同分支</div>
          <div v-else-if="preview && preview.fileCount === 0" class="muted" style="margin-top:6px">两个分支没有差异，无需发起 PR</div>
        </div>
      </el-form-item>
      <el-form-item label="标题" required>
        <el-input v-model="form.title" placeholder="简要描述本次变更" />
      </el-form-item>
      <el-form-item label="描述">
        <el-input v-model="form.description" type="textarea" :rows="4" placeholder="变更说明（可选）" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="loading" :disabled="sameBranch" @click="create">发起PR</el-button>
        <el-button @click="$router.back()">取消</el-button>
      </el-form-item>
    </el-form>
    <template v-if="preview">
      <el-divider>变更预览（{{ preview.fileCount }} 个文件，+{{ preview.additions }} -{{ preview.deletions }}）</el-divider>
      <DiffViewer :diff="preview" />
    </template>
  </div>
</template>

<script setup>
import { computed, inject, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../../api'
import DiffViewer from '../../components/DiffViewer.vue'

const repoId = inject('repoId')
const repo = inject('repo')
const router = useRouter()
const route = useRoute()
const branches = ref([])
const preview = ref(null)
const loading = ref(false)
const form = reactive({ title: '', description: '', sourceBranch: '', targetBranch: '' })
const sameBranch = computed(() => !!form.sourceBranch && form.sourceBranch === form.targetBranch)

async function loadPreview() {
  if (!form.sourceBranch || !form.targetBranch || form.sourceBranch === form.targetBranch) {
    preview.value = null
    return
  }
  try {
    preview.value = await api.get(`/repos/${repoId.value}/code/diff`, {
      params: { base: form.targetBranch, head: form.sourceBranch }
    })
  } catch { preview.value = null }
}

async function create() {
  if (!form.title) return ElMessage.warning('请输入标题')
  if (!form.sourceBranch || !form.targetBranch) return ElMessage.warning('请选择分支')
  loading.value = true
  try {
    const pr = await api.post(`/repos/${repoId.value}/prs`, form)
    ElMessage.success('PR已发起')
    router.push(`/repo/${repoId.value}/pr/${pr.id}`)
  } finally { loading.value = false }
}

watch(() => [form.sourceBranch, form.targetBranch], loadPreview)
onMounted(async () => {
  try {
    branches.value = await api.get(`/repos/${repoId.value}/code/branches`)
  } catch { /* 拦截器已提示 */ }
  // 支持从提交图谱等入口带 query 预填分支
  form.targetBranch = String(route.query.target || repo.value?.defaultBranch || 'master')
  if (route.query.source) form.sourceBranch = String(route.query.source)
})
</script>