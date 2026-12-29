<template>
  <div class="page narrow-page">
    <div class="card">
      <h1 class="page-title">新建仓库</h1>
      <el-form :model="form" label-width="100px">
        <el-form-item label="仓库名称" required>
          <el-input v-model="form.name" placeholder="如 my-project（字母/数字/._-）" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="仓库描述（可选）" />
        </el-form-item>
        <el-form-item label="可见性">
          <el-radio-group v-model="form.isPublic">
            <el-radio :value="false">私有（仅成员可见）</el-radio>
            <el-radio :value="true">公开（所有人可读）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="初始化">
          <el-checkbox v-model="form.initReadme">创建 README.md 初始提交</el-checkbox>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" @click="create">创建仓库</el-button>
          <el-button @click="$router.back()">取消</el-button>
        </el-form-item>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../api'

const router = useRouter()
const loading = ref(false)
const form = reactive({ name: '', description: '', isPublic: false, initReadme: true })

async function create() {
  if (!form.name) return ElMessage.warning('请输入仓库名称')
  loading.value = true
  try {
    const repo = await api.post('/repos', form)
    ElMessage.success('创建成功')
    router.push(`/repo/${repo.id}`)
  } finally { loading.value = false }
}
</script>

<style scoped>
.narrow-page { max-width: 640px; }
</style>