<template>
  <div class="card">
    <div class="flex list-toolbar">
      <h2 class="section-title">仓库成员</h2>
      <div class="spacer"></div>
      <el-button v-if="canAdmin" type="primary" size="small" @click="dialog = true">添加成员</el-button>
    </div>
    <el-table v-loading="loading" :data="members" empty-text="暂无成员">
      <el-table-column label="用户" :min-width="isMobile ? 112 : 200">
        <template #default="{ row }">
          <span class="member-cell">
            <Avatar :name="row.nickname" :size="24" />
            <b>{{ row.nickname }}</b> <span class="muted">@{{ row.username }}</span>
            <span v-if="isMobile" class="muted member-joined" :title="fmtTime(row.joinedAt)">{{ timeAgo(row.joinedAt) }}加入</span>
          </span>
        </template>
      </el-table-column>
      <el-table-column label="角色" :width="isMobile ? 106 : 160">
        <template #default="{ row }">
          <el-select v-if="canAdmin && row.role !== 'OWNER'" :model-value="row.role" size="small" :aria-label="`修改 ${row.nickname} 的角色`" @change="r => changeRole(row, r)">
            <el-option label="管理员" value="ADMIN" />
            <el-option label="开发者" value="DEVELOPER" />
            <el-option label="访客" value="GUEST" />
          </el-select>
          <el-tag v-else size="small" type="warning">{{ roleLabel[row.role] }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column v-if="!isMobile" label="加入时间" width="170">
        <template #default="{ row }"><span class="muted" :title="fmtTime(row.joinedAt)">{{ timeAgo(row.joinedAt) }}</span></template>
      </el-table-column>
      <el-table-column label="操作" :width="isMobile ? 90 : 100">
        <template #default="{ row }">
          <el-button v-if="canAdmin && row.role !== 'OWNER'" size="small" text type="danger" @click="remove(row)">移除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialog" title="添加成员" width="440px">
      <el-form label-width="70px">
        <el-form-item label="用户名"><el-input v-model="form.username" placeholder="平台已注册用户名" /></el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.role" style="width:100%" aria-label="成员角色">
            <el-option label="管理员（管理成员与设置）" value="ADMIN" />
            <el-option label="开发者（推送/PR/Issue）" value="DEVELOPER" />
            <el-option label="访客（只读）" value="GUEST" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="add">添加</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { inject, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../../api'
import { useIsMobile } from '../../utils/viewport'
import { fmtTime, timeAgo } from '../../utils/format'
import Avatar from '../../components/Avatar.vue'

const repoId = inject('repoId')
const canAdmin = inject('canAdmin')
const isMobile = useIsMobile()
const members = ref([])
const loading = ref(false)
const dialog = ref(false)
const form = reactive({ username: '', role: 'DEVELOPER' })
const roleLabel = { OWNER: '拥有者', ADMIN: '管理员', DEVELOPER: '开发者', GUEST: '访客' }

async function load() {
  loading.value = true
  try { members.value = await api.get(`/repos/${repoId.value}/members`) } catch { /* 拦截器已提示 */ } finally { loading.value = false }
}

async function add() {
  if (!form.username) return ElMessage.warning('请输入用户名')
  await api.post(`/repos/${repoId.value}/members`, form)
  ElMessage.success('已添加')
  dialog.value = false
  form.username = ''
  load()
}

async function changeRole(row, role) {
  await api.put(`/repos/${repoId.value}/members/${row.id}`, { role })
  ElMessage.success('角色已更新')
  load()
}

async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认移除成员 ${row.nickname}？`, '提示', { type: 'warning' })
  } catch { return }
  await api.delete(`/repos/${repoId.value}/members/${row.id}`)
  ElMessage.success('已移除')
  load()
}

onMounted(load)
</script>

<style scoped>
.list-toolbar { margin-bottom: 12px; flex-wrap: wrap; row-gap: 8px; }
.member-cell { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.member-joined { width: 100%; font-size: 12px; }
</style>