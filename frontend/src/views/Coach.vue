<template>
  <div class="page coach">
    <div class="coach-head">
      <div>
        <h1><el-icon :size="20"><GraduationCap /></el-icon> Git 教练</h1>
        <p class="muted head-sub">基于平台知识库的检索增强问答 · 回答由 AI 生成，仅供参考</p>
      </div>
      <el-button size="small" :disabled="streaming" @click="newSession">
        <el-icon><Plus /></el-icon>&nbsp;新对话
      </el-button>
    </div>

    <div ref="listEl" class="chat-box card">
      <div v-if="!messages.length" class="empty">
        <div class="empty-icon"><el-icon :size="28"><GraduationCap /></el-icon></div>
        <h2>Git 卡住了？问教练。</h2>
        <p class="muted">概念、命令、冲突、PR 流程……用大白话讲给你听。每条回答会标注参考的知识块，点开可核对原文。</p>
        <div class="suggests">
          <el-button v-for="s in suggests" :key="s" class="suggest" round size="small" @click="send(s)">{{ s }}</el-button>
        </div>
      </div>

      <div v-for="(m, i) in messages" :key="i" class="msg" :class="m.role">
        <div class="msg-meta">
          <Avatar v-if="m.role === 'user'" :name="store.user?.nickname || store.user?.username" :size="22" />
          <span v-else class="coach-badge"><el-icon :size="13"><GraduationCap /></el-icon></span>
          <span class="msg-name">{{ m.role === 'user' ? (store.user?.nickname || '我') : 'Git 教练' }}</span>
        </div>
        <div class="msg-body">
          <template v-for="(seg, k) in renderSegs(m.content)" :key="k">
            <pre v-if="seg.code" class="mono code-seg">{{ seg.text }}</pre>
            <div v-else class="text-seg">
              <template v-for="(p, j) in inlineParts(seg.text)" :key="j">
                <strong v-if="p.b">{{ p.s }}</strong>
                <code v-else-if="p.c" class="inline-code mono">{{ p.s }}</code>
                <template v-else>{{ p.s }}</template>
              </template>
            </div>
          </template>
          <span v-if="m.streaming" class="cursor"></span>
          <div v-if="m.error" class="msg-error">{{ m.error }}</div>
          <template v-if="m.role === 'assistant' && m.refs && m.refs.length">
            <div class="refs">
              <span class="refs-label">参考</span>
              <el-button v-for="r in m.refs" :key="r.id" class="ref-chip" :class="{ open: m.openRef === r.id }"
                      round size="small" @click="m.openRef = m.openRef === r.id ? null : r.id">{{ r.title }}</el-button>
            </div>
            <div v-if="m.openRef" class="ref-content">{{ refContent(m) }}</div>
          </template>
        </div>
      </div>
    </div>

    <div class="input-bar card">
      <el-input v-model="input" type="textarea" :autosize="{ minRows: 1, maxRows: 5 }" resize="none"
                aria-label="向 Git 教练提问"
                placeholder="问问 Git 或平台使用的问题…（Enter 发送，Shift+Enter 换行）"
                :disabled="streaming" @keydown.enter.exact.prevent="send()" />
      <el-button v-if="!streaming" type="primary" :disabled="!input.trim()" aria-label="发送" title="发送" @click="send()">
        <el-icon :size="16"><ArrowUp /></el-icon>
      </el-button>
      <el-button v-else @click="stop">停止</el-button>
    </div>
  </div>
</template>

<script setup>
import { nextTick, reactive, ref } from 'vue'
import GraduationCap from '~icons/lucide/graduation-cap'
import Plus from '~icons/lucide/plus'
import ArrowUp from '~icons/lucide/arrow-up'
import { streamSSE } from '../utils/sse'
import api from '../api'
import { useUserStore } from '../stores/user'
import Avatar from '../components/Avatar.vue'

const store = useUserStore()
const messages = ref([])
const input = ref('')
const streaming = ref(false)
const listEl = ref(null)
let sessionId = crypto.randomUUID()
let abort = null

const suggests = [
  'commit 和 push 有什么区别？',
  '什么是分支？',
  '遇到冲突怎么解决？',
  'merge 和 rebase 怎么选？',
  '为什么不能 force push？',
  '怎么发起一个 PR？'
]

function newSession() {
  messages.value = []
  sessionId = crypto.randomUUID()
}

function stop() {
  // 通知后端取消生成并释放会话占用，否则立即再问会被"还在生成中"拒绝
  api.post('/coach/stop', { sessionId }).catch(() => {})
  if (abort) abort.abort()
}

async function send(text) {
  const q = (typeof text === 'string' ? text : input.value).trim()
  if (!q || streaming.value) return
  input.value = ''
  messages.value.push({ role: 'user', content: q })
  const m = reactive({ role: 'assistant', content: '', refs: [], streaming: true, openRef: null, error: null })
  messages.value.push(m)
  streaming.value = true
  scrollBottom(true)
  abort = new AbortController()
  try {
    await streamSSE('/api/coach/chat', {
      method: 'POST',
      body: { sessionId, message: q },
      signal: abort.signal,
      onEvent(ev, data) {
        if (ev === 'refs') m.refs = data
        else if (ev === 'delta') { m.content += data.text; scrollBottom() }
        else if (ev === 'error') m.error = data.message || '生成失败'
      }
    })
  } catch (e) {
    if (e.name === 'AbortError') {
      if (!m.content) m.error = '已停止'
    } else {
      m.error = e.message || '请求失败'
    }
  } finally {
    m.streaming = false
    streaming.value = false
    scrollBottom()
  }
}

/** 轻量渲染：按 ``` 围栏切分为文本段与代码段，无第三方 markdown 依赖 */
function renderSegs(content) {
  if (!content) return []
  const parts = content.split('```')
  const segs = []
  parts.forEach((p, i) => {
    if (i % 2 === 1) {
      const code = p.replace(/^[a-zA-Z]*\n/, '').replace(/\n$/, '')
      if (code) segs.push({ code: true, text: code })
    } else if (p.trim()) {
      segs.push({ code: false, text: p.replace(/^\n+|\n+$/g, '') })
    }
  })
  return segs
}

/** 兜底渲染模型偶尔输出的 **加粗** 与 `行内代码`（先按围栏切段，再切内联标记） */
function inlineParts(text) {
  return text.split(/(\*\*[^*]+\*\*|`[^`]+`)/g).filter(s => s).map(s => {
    if (s.startsWith('**') && s.endsWith('**')) return { b: true, s: s.slice(2, -2) }
    if (s.startsWith('`') && s.endsWith('`') && s.length > 2) return { c: true, s: s.slice(1, -1) }
    return { s }
  })
}

function refContent(m) {
  const r = m.refs.find(x => x.id === m.openRef)
  return r ? r.content : ''
}

function scrollBottom(force) {
  nextTick(() => {
    const el = listEl.value
    if (!el) return
    const nearBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 140
    if (force || nearBottom) el.scrollTop = el.scrollHeight
  })
}
</script>

<style scoped>
.coach { max-width: 820px; display: flex; flex-direction: column; height: calc(100vh - 58px); padding-bottom: 16px; }
.coach-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; padding: 6px 2px 12px; }
.coach-head h1 { margin: 0; font-size: 20px; display: flex; align-items: center; gap: 8px; }
.coach-head h1 .el-icon { color: var(--primary-bright); }
.head-sub { margin: 4px 0 0; font-size: var(--text-xs); }

.chat-box { flex: 1; overflow-y: auto; padding: 18px; min-height: 0; }

.empty { text-align: center; padding: 48px 20px 20px; }
.empty-icon {
  width: 56px; height: 56px; margin: 0 auto 14px; border-radius: var(--radius-xxl);
  display: flex; align-items: center; justify-content: center; color: var(--primary-bright);
  background: rgba(var(--primary-rgb), .12); border: 1px solid rgba(var(--primary-bright-rgb), .32);
}
.empty h2 { margin: 0 0 8px; font-size: 18px; font-weight: 600; }
.empty p { max-width: 460px; margin: 0 auto 22px; font-size: 13px; line-height: 1.8; }
.suggests { display: flex; flex-wrap: wrap; gap: 9px; justify-content: center; max-width: 560px; margin: 0 auto; }
.suggest {
  --el-button-bg-color: var(--bg-soft);
  --el-button-border-color: var(--border-bright);
  --el-button-text-color: var(--text);
  --el-button-hover-bg-color: rgba(var(--primary-rgb), .10);
  --el-button-hover-border-color: var(--primary);
  --el-button-hover-text-color: var(--primary-bright);
  --el-button-active-bg-color: rgba(var(--primary-rgb), .16);
  --el-button-active-border-color: var(--primary);
  --el-button-active-text-color: var(--primary-bright);
  height: auto; padding: 7px 14px; font-size: 13px; font-family: inherit;
  transition: transform 160ms var(--ease-out), border-color 150ms ease, color 150ms ease, background-color 150ms ease;
}
@media (hover: hover) and (pointer: fine) {
  .suggest:hover { transform: translateY(-1px); }
}
.suggests .suggest + .suggest { margin-left: 0; }

.msg { margin-bottom: 18px; }
.msg-meta { display: flex; align-items: center; gap: 7px; margin-bottom: 6px; }
.msg-name { font-size: 12.5px; color: var(--muted); }
.coach-badge {
  width: 22px; height: 22px; border-radius: var(--radius-md); display: inline-flex; align-items: center; justify-content: center;
  color: #fff; background: var(--primary-action);
}
.msg-body { font-size: var(--text-sm); line-height: 1.85; }
.msg.user .msg-body {
  background: rgba(var(--primary-rgb), .07); border: 1px solid rgba(var(--primary-bright-rgb), .18);
  border-radius: var(--radius-lg); padding: 9px 14px;
}
.text-seg { white-space: pre-wrap; word-break: break-word; color: var(--text-soft); }
.text-seg strong { color: var(--text); font-weight: 600; }
.inline-code {
  background: var(--code-bg); border: 1px solid var(--border); border-radius: var(--radius-xs);
  padding: 0 5px; font-size: 12px; color: var(--primary-bright);
}
.text-seg + .text-seg, .code-seg + .text-seg, .text-seg + .code-seg { margin-top: 8px; }
.code-seg {
  margin: 0; background: var(--code-bg); border: 1px solid var(--border); border-radius: var(--radius-md);
  padding: 10px 14px; font-size: var(--text-xs); line-height: 1.8; color: var(--code-fg);
  white-space: pre-wrap; word-break: break-all;
}
.cursor { display: inline-block; width: 7px; height: 15px; background: var(--accent); vertical-align: -2px; animation: blink 1s steps(2) infinite; }
@keyframes blink { 50% { opacity: 0; } }
.msg-error { margin-top: 6px; color: var(--danger-bright); font-size: 12.5px; }

.refs { display: flex; flex-wrap: wrap; align-items: center; gap: 7px; margin-top: 10px; }
.refs-label { font-size: var(--text-2xs); color: var(--muted); }
.ref-chip {
  --el-button-bg-color: transparent;
  --el-button-border-color: var(--border-bright);
  --el-button-text-color: var(--muted);
  --el-button-hover-bg-color: transparent;
  --el-button-hover-border-color: var(--primary);
  --el-button-hover-text-color: var(--primary-bright);
  --el-button-active-bg-color: rgba(var(--primary-rgb), .10);
  --el-button-active-border-color: var(--primary);
  --el-button-active-text-color: var(--primary-bright);
  height: auto; padding: 2px 10px; font-size: var(--text-2xs); font-family: inherit;
  transition: color 150ms ease, border-color 150ms ease, background-color 150ms ease;
}
.ref-chip.open {
  --el-button-bg-color: rgba(var(--primary-rgb), .12);
  --el-button-border-color: var(--primary);
  --el-button-text-color: var(--primary-bright);
}
.refs .ref-chip + .ref-chip { margin-left: 0; }
.ref-content {
  margin-top: 8px; padding: 10px 14px; background: var(--bg-soft); border: 1px solid var(--border);
  border-radius: var(--radius-md); font-size: var(--text-xs); line-height: 1.8; color: var(--muted);
  white-space: pre-wrap; max-height: 240px; overflow-y: auto;
}

.input-bar { display: flex; align-items: flex-end; gap: 10px; padding: 10px 12px; margin-top: 12px; flex-shrink: 0; }
.input-bar .el-input { flex: 1; }
.input-bar :deep(.el-textarea__inner) { background: transparent; box-shadow: none; border: none; padding: 6px 4px; }
@media (prefers-reduced-motion: reduce) {
  .suggest, .ref-chip { transition: border-color 150ms ease, color 150ms ease, background-color 150ms ease; }
  .suggest:hover { transform: none; }
  .cursor { animation: none; }
}
</style>