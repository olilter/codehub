<template>
  <div v-loading="!issue && !loadError">
    <div v-if="loadError" class="card state-card">
      <h3>无法加载任务</h3>
      <p class="muted">{{ loadError }}</p>
      <el-button type="primary" @click="load">重试</el-button>
    </div>
    <template v-if="issue">
      <div class="card">
        <div class="flex issue-head-row">
          <el-tag :type="issue.status === 'OPEN' ? 'success' : 'info'">{{ issue.status === 'OPEN' ? '打开' : '已关闭' }}</el-tag>
          <h2 class="issue-title">#{{ issue.number }} {{ issue.title }}</h2>
          <div class="spacer"></div>
          <el-button size="small" @click="$router.push(`/repo/${repoId}/issues`)">返回列表</el-button>
        </div>
        <div class="muted issue-meta">
          <Avatar :name="issue.author?.nickname" :size="20" class="inline-avatar" />
          <b>{{ issue.author?.nickname }}</b> 创建于 <span :title="fmtTime(issue.createdAt)">{{ timeAgo(issue.createdAt) }}</span>
          <template v-if="issue.assignee"> · 指派给 <b>{{ issue.assignee.nickname }}</b></template>
        </div>
        <p v-if="issue.content" class="pre-wrap">{{ issue.content }}</p>
        <div v-if="canDevelop" class="flex issue-actions">
          <el-select v-model="assigneeId" placeholder="指派给…" class="assignee-select" aria-label="指派给" clearable size="small">
            <el-option v-for="m in members" :key="m.id" :label="m.nickname" :value="m.id" />
          </el-select>
          <el-button size="small" @click="assign">更新指派</el-button>
          <div class="spacer"></div>
          <el-button v-if="issue.status === 'OPEN'" size="small" type="warning" @click="setStatus('CLOSED')">关闭任务</el-button>
          <el-button v-else size="small" type="success" @click="setStatus('OPEN')">重新打开</el-button>
        </div>
      </div>

      <div class="card">
        <h3 class="card-title">评论 ({{ issue.comments?.length || 0 }})</h3>
        <div v-for="c in issue.comments" :key="c.id" class="comment">
          <div class="flex">
            <Avatar :name="c.user?.nickname" :size="22" />
            <b>{{ c.user?.nickname }}</b>
            <span class="muted" :title="fmtTime(c.createdAt)">{{ timeAgo(c.createdAt) }}</span>
            <div class="spacer"></div>
            <el-button v-if="c.canDelete" size="small" text type="danger" @click="removeComment(c.id)">删除</el-button>
          </div>
          <div class="pre-wrap mt-4">{{ c.content }}</div>
        </div>
        <el-empty v-if="!issue.comments?.length" description="暂无评论" :image-size="60" />
        <template v-if="canDevelop">
          <el-divider />
          <el-input v-model="newComment" type="textarea" :rows="3" placeholder="发表评论…" />
          <el-button type="primary" class="mt-8" @click="postComment">评论</el-button>
        </template>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, inject, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import api from '../../api'
import { fmtTime, timeAgo } from '../../utils/format'
import Avatar from '../../components/Avatar.vue'

const route = useRoute()
const repoId = inject('repoId')
const canDevelop = inject('canDevelop')
const issue = ref(null)
const loadError = ref('')
const members = ref([])
const newComment = ref('')
const assigneeId = ref(null)

const issueId = computed(() => route.params.issueId)

async function load() {
  loadError.value = ''
  try {
    issue.value = await api.get(`/issues/${issueId.value}`)
  } catch (e) {
    loadError.value = e.message || '任务不存在或无权访问'
    return
  }
  assigneeId.value = issue.value.assignee?.id || null
}

async function postComment() {
  if (!newComment.value.trim()) return ElMessage.warning('请输入评论内容')
  await api.post(`/issues/${issueId.value}/comments`, { content: newComment.value })
  newComment.value = ''
  load()
}

async function removeComment(commentId) {
  await api.delete(`/issues/${issueId.value}/comments/${commentId}`)
  load()
}

async function assign() {
  await api.put(`/issues/${issueId.value}/assignee`, { assigneeId: assigneeId.value })
  ElMessage.success('指派已更新')
  load()
}

async function setStatus(s) {
  await api.put(`/issues/${issueId.value}/status`, { status: s })
  load()
}

watch(issueId, load)
onMounted(async () => {
  load()
  try { members.value = await api.get(`/repos/${repoId.value}/members`) } catch { /* 忽略 */ }
})
</script>

<style scoped>
.issue-head-row { flex-wrap: wrap; row-gap: 6px; }
.issue-title { margin: 0; font-size: 18px; overflow-wrap: anywhere; }
.issue-meta { margin-top: 8px; }
.inline-avatar { vertical-align: -5px; margin-right: 4px; }
.issue-actions { flex-wrap: wrap; row-gap: 8px; }
.assignee-select { width: 180px; }
.mt-4 { margin-top: 4px; }
.mt-8 { margin-top: 8px; }
.pre-wrap { white-space: pre-wrap; overflow-wrap: anywhere; }
.card > .card-title { margin-bottom: 10px; }
.comment { padding: 10px 0; border-bottom: 1px solid var(--border); }
.comment .flex { flex-wrap: wrap; row-gap: 4px; }
@media (max-width: 520px) {
  .assignee-select { width: 100%; }
  .issue-actions .spacer { display: none; }
}
</style>