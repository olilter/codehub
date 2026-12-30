<template>
  <div class="page notif-page">
    <div class="card">
      <div class="flex">
        <h1 class="notif-title">站内通知</h1>
        <div class="spacer"></div>
        <el-checkbox v-model="unreadOnly" @change="load">只看未读</el-checkbox>
        <el-button size="small" @click="readAll">全部已读</el-button>
      </div>
      <el-empty v-if="!list.length" description="暂无通知" />
      <div v-for="n in list" :key="n.id" class="notif" :class="{ unread: !n.isRead }" @click="open(n)">
        <div class="flex">
          <el-tag size="small" :type="tagType(n.type)">{{ typeLabel[n.type] || n.type }}</el-tag>
          <b>{{ n.title }}</b>
          <div class="spacer"></div>
          <span class="muted" :title="fmtTime(n.createdAt)">{{ timeAgo(n.createdAt) }}</span>
        </div>
        <div class="muted" style="margin-top:4px">{{ n.content }}</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import api from '../api'
import { useUserStore } from '../stores/user'
import { fmtTime, timeAgo } from '../utils/format'

const router = useRouter()
const store = useUserStore()
const list = ref([])
const unreadOnly = ref(false)
const typeLabel = {
  PR_CREATED: '评审请求', PR_COMMENTED: '评论', PR_REVIEWED: '审核', PR_MERGED: '合并',
  PR_AI_REVIEWED: 'AI初审', ISSUE_ASSIGNED: '指派', ISSUE_COMMENTED: '评论'
}

function tagType(t) {
  return { PR_CREATED: 'primary', PR_REVIEWED: 'warning', PR_MERGED: 'success', PR_AI_REVIEWED: 'info', ISSUE_ASSIGNED: 'danger' }[t] || 'info'
}

async function load() {
  try {
    list.value = await api.get('/notifications', { params: { unreadOnly: unreadOnly.value, limit: 100 } })
  } catch { /* 错误提示由 api 拦截器统一处理 */ }
}

async function open(n) {
  if (!n.isRead) {
    await api.post(`/notifications/${n.id}/read`)
    n.isRead = 1
    store.refreshUnread()
  }
  if (n.link) router.push(n.link)
}

async function readAll() {
  await api.post('/notifications/read-all')
  store.refreshUnread()
  load()
}

onMounted(load)
</script>

<style scoped>
.notif-page { max-width: 800px; }
.notif-title { margin: 0; font-size: 18px; font-weight: 600; color: var(--text); letter-spacing: .2px; }
/* 常驻透明左边框，避免已读/未读切换时内容横向跳动 */
.notif { padding: 12px; border-bottom: 1px solid var(--border); border-left: 3px solid transparent; cursor: pointer; }
.notif:hover { background: var(--card-hover); }
.notif.unread { border-left-color: var(--primary); }
.notif .muted { overflow-wrap: anywhere; }
</style>