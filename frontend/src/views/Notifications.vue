<template>
  <div class="page" style="max-width:800px">
    <div class="card">
      <div class="flex">
        <h3 style="margin:0">站内通知</h3>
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
          <span class="muted">{{ fmt(n.createdAt) }}</span>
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

const router = useRouter()
const store = useUserStore()
const list = ref([])
const unreadOnly = ref(false)
const typeLabel = {
  PR_CREATED: '评审请求', PR_COMMENTED: '评论', PR_REVIEWED: '审核', PR_MERGED: '合并',
  ISSUE_ASSIGNED: '指派', ISSUE_COMMENTED: '评论'
}

function tagType(t) {
  return { PR_CREATED: 'primary', PR_REVIEWED: 'warning', PR_MERGED: 'success', ISSUE_ASSIGNED: 'danger' }[t] || 'info'
}
function fmt(t) { return t ? t.replace('T', ' ').slice(0, 16) : '' }

async function load() {
  list.value = await api.get('/notifications', { params: { unreadOnly: unreadOnly.value, limit: 100 } })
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
.notif { padding: 12px; border-bottom: 1px solid var(--border); cursor: pointer; }
.notif:hover { background: var(--card-hover); }
.notif.unread { border-left: 3px solid var(--primary); }
</style>