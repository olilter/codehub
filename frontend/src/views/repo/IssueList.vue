<template>
  <div class="card">
    <div class="flex list-toolbar">
      <el-radio-group v-model="status" @change="load">
        <el-radio-button value="ALL">全部</el-radio-button>
        <el-radio-button value="OPEN">打开</el-radio-button>
        <el-radio-button value="CLOSED">已关闭</el-radio-button>
      </el-radio-group>
      <div class="spacer"></div>
      <el-button v-if="canDevelop" type="primary" size="small" @click="dialog = true">新建任务</el-button>
    </div>
    <el-table v-loading="loading" :data="issues" empty-text="暂无任务" class="row-link" @row-click="openRow">
      <el-table-column label="标题" min-width="220">
        <template #default="{ row }">
          <el-tag :type="row.status === 'OPEN' ? 'success' : 'info'" size="small" class="issue-tag">{{ row.status === 'OPEN' ? '打开' : '已关闭' }}</el-tag>
          <router-link :to="`/repo/${repoId}/issue/${row.id}`" class="issue-link">#{{ row.number }} {{ row.title }}</router-link>
          <div v-if="isMobile" class="muted issue-sub">
            指派给 {{ row.assignee?.nickname || '未指派' }} · {{ row.commentCount }} 评论 ·
            <span :title="fmtTime(row.createdAt)">{{ timeAgo(row.createdAt) }}</span>
          </div>
        </template>
      </el-table-column>
      <el-table-column v-if="!isMobile" label="发起人" width="110">
        <template #default="{ row }">{{ row.author?.nickname }}</template>
      </el-table-column>
      <el-table-column v-if="!isMobile" label="指派人" width="110">
        <template #default="{ row }">{{ row.assignee?.nickname || '-' }}</template>
      </el-table-column>
      <el-table-column v-if="!isMobile" label="评论" prop="commentCount" width="70" />
      <el-table-column v-if="!isMobile" label="创建时间" width="160">
        <template #default="{ row }"><span class="muted" :title="fmtTime(row.createdAt)">{{ timeAgo(row.createdAt) }}</span></template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialog" title="新建任务" width="520px">
      <el-form label-width="70px">
        <el-form-item label="标题" required><el-input v-model="form.title" /></el-form-item>
        <el-form-item label="内容"><el-input v-model="form.content" type="textarea" :rows="4" /></el-form-item>
        <el-form-item label="指派给">
          <el-select v-model="form.assigneeId" clearable style="width:100%" placeholder="不指派" aria-label="指派给">
            <el-option v-for="m in members" :key="m.id" :label="m.nickname" :value="m.id" />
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
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../../api'
import { useIsMobile } from '../../utils/viewport'
import { fmtTime, timeAgo } from '../../utils/format'

const router = useRouter()
const repoId = inject('repoId')
const canDevelop = inject('canDevelop')
const isMobile = useIsMobile()
const issues = ref([])
const members = ref([])
const status = ref('ALL')
const loading = ref(false)
const dialog = ref(false)
const form = reactive({ title: '', content: '', assigneeId: null })

function openRow(row) { router.push(`/repo/${repoId.value}/issue/${row.id}`) }

async function load() {
  loading.value = true
  try {
    issues.value = await api.get(`/repos/${repoId.value}/issues`, { params: { status: status.value } })
  } catch { /* 拦截器已提示 */ } finally { loading.value = false }
}

async function create() {
  if (!form.title) return ElMessage.warning('请输入标题')
  await api.post(`/repos/${repoId.value}/issues`, form)
  ElMessage.success('创建成功')
  dialog.value = false
  form.title = ''; form.content = ''; form.assigneeId = null
  load()
}

onMounted(async () => {
  load()
  try { members.value = await api.get(`/repos/${repoId.value}/members`) } catch { /* 忽略 */ }
})
</script>

<style scoped>
.list-toolbar { margin-bottom: 12px; flex-wrap: wrap; row-gap: 8px; }
.issue-tag { margin-right: 8px; }
.issue-link { font-weight: 600; }
.issue-sub { margin-top: 2px; }
</style>