<template>
  <div>
    <div class="flex" style="margin-bottom:12px">
      <el-radio-group v-model="viewMode" size="small">
        <el-radio-button value="list">列表视图</el-radio-button>
        <el-radio-button value="graph">星图视图</el-radio-button>
      </el-radio-group>
      <div class="spacer"></div>
      <template v-if="canDevelop && viewMode === 'graph'">
        <el-button size="small" @click="openCreate('tag')">新建标签</el-button>
        <el-button size="small" type="primary" @click="openCreate('branch')">新建分支</el-button>
      </template>
    </div>

    <CommitGraph v-if="viewMode === 'graph'" :key="graphKey" :repo-id="repoId" />

    <template v-else>
    <div class="card">
      <div class="flex" style="margin-bottom:12px">
        <h3 style="margin:0">分支</h3>
        <div class="spacer"></div>
        <el-button v-if="canDevelop" type="primary" size="small" @click="openCreate('branch')">新建分支</el-button>
      </div>
      <el-table :data="branches" empty-text="暂无分支">
        <el-table-column label="分支名" min-width="220">
          <template #default="{ row }">
            <span class="mono">{{ row.name }}</span>
            <el-tag v-if="row.isDefault" size="small" type="success" style="margin-left:8px">默认</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="HEAD" width="120">
          <template #default="{ row }">
            <router-link :to="`/repo/${repoId}/commit/${row.sha}`" class="mono muted">{{ row.sha.slice(0, 7) }}</router-link>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180">
          <template #default="{ row }">
            <router-link :to="`/repo/${repoId}/code?ref=${row.name}`"><el-button size="small" text type="primary">浏览</el-button></router-link>
            <el-button v-if="canDevelop && !row.isDefault" size="small" text type="danger" @click="del('branches', row.name)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="card">
      <div class="flex" style="margin-bottom:12px">
        <h3 style="margin:0">标签</h3>
        <div class="spacer"></div>
        <el-button v-if="canDevelop" type="primary" size="small" @click="openCreate('tag')">新建标签</el-button>
      </div>
      <el-table :data="tags" empty-text="暂无标签">
        <el-table-column label="标签名" min-width="200">
          <template #default="{ row }"><span class="mono">{{ row.name }}</span></template>
        </el-table-column>
        <el-table-column label="指向提交" width="120">
          <template #default="{ row }">
            <router-link :to="`/repo/${repoId}/commit/${row.sha}`" class="mono muted">{{ row.sha.slice(0, 7) }}</router-link>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100">
          <template #default="{ row }">
            <el-button v-if="canDevelop" size="small" text type="danger" @click="del('tags', row.name)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
    </template>

    <el-dialog v-model="dialog" :title="kind === 'branch' ? '新建分支' : '新建标签'" width="440px">
      <el-form label-width="80px">
        <el-form-item :label="kind === 'branch' ? '分支名' : '标签名'">
          <el-input v-model="form.name" placeholder="如 feature/login 或 v1.0.0" />
        </el-form-item>
        <el-form-item label="基于">
          <el-select v-model="form.fromRef" style="width:100%" filterable>
            <el-option v-for="b in branches" :key="b.name" :label="b.name" :value="b.name" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="create">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { inject, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../../api'
import CommitGraph from '../../components/CommitGraph.vue'

const repoId = inject('repoId')
const repo = inject('repo')
const canDevelop = inject('canDevelop')
const branches = ref([])
const tags = ref([])
const dialog = ref(false)
const kind = ref('branch')
const form = reactive({ name: '', fromRef: '' })
const viewMode = ref('list')
const graphKey = ref(0)

async function load() {
  branches.value = await api.get(`/repos/${repoId.value}/code/branches`)
  tags.value = await api.get(`/repos/${repoId.value}/code/tags`)
}

function openCreate(k) {
  kind.value = k
  form.name = ''
  form.fromRef = repo.value?.defaultBranch || 'master'
  dialog.value = true
}

async function create() {
  if (!form.name) return ElMessage.warning('请输入名称')
  await api.post(`/repos/${repoId.value}/code/${kind.value === 'branch' ? 'branches' : 'tags'}`, form)
  ElMessage.success('创建成功')
  dialog.value = false
  load()
  graphKey.value++
}

async function del(type, name) {
  try {
    await ElMessageBox.confirm(`确认删除${type === 'branches' ? '分支' : '标签'} ${name}？`, '提示', { type: 'warning' })
  } catch { return }
  await api.delete(`/repos/${repoId.value}/code/${type}`, { params: { name } })
  ElMessage.success('已删除')
  load()
  graphKey.value++
}

onMounted(load)
</script>