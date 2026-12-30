<template>
  <div v-loading="!pr && !loadError">
    <div v-if="loadError" class="card state-card">
      <h3>无法加载 PR</h3>
      <p class="muted">{{ loadError }}</p>
      <el-button type="primary" @click="reload">重试</el-button>
    </div>
    <template v-if="pr">
      <div class="card">
        <div class="flex pr-head-row">
          <el-tag :type="statusTag(pr.status)">{{ statusLabel[pr.status] }}</el-tag>
          <h2 class="pr-title">#{{ pr.number }} {{ pr.title }}</h2>
          <div class="spacer"></div>
          <el-button size="small" @click="$router.push(`/repo/${repoId}/prs`)">返回列表</el-button>
        </div>
        <div class="muted pr-meta">
          <Avatar :name="pr.author?.nickname" :size="20" class="inline-avatar" />
          <b>{{ pr.author?.nickname }}</b> 发起于 <span :title="fmtTime(pr.createdAt)">{{ timeAgo(pr.createdAt) }}</span> ·
          <span class="mono">{{ pr.sourceBranch }} → {{ pr.targetBranch }}</span>
        </div>
        <p v-if="pr.description" class="pre-wrap">{{ pr.description }}</p>

        <el-alert v-if="preview && active" class="mt-8" :type="preview.clean ? 'success' : 'error'" :closable="false">
          <template v-if="preview.alreadyUpToDate">目标分支已包含源分支全部提交</template>
          <template v-else-if="preview.clean">可以干净合并（无冲突）</template>
          <template v-else>存在合并冲突：{{ preview.conflicts.join(', ') }}，请先在本地解决冲突后推送</template>
        </el-alert>

        <div v-if="active" class="flex pr-actions">
          <template v-if="canDevelop">
            <el-button v-if="!isAuthor" type="success" @click="reviewDialog('APPROVED')">审核通过</el-button>
            <el-button v-if="!isAuthor" type="danger" @click="reviewDialog('REJECTED')">拒绝</el-button>
            <el-button v-if="canMerge" type="primary" :disabled="preview && !preview.clean" @click="doMerge">执行合并</el-button>
            <el-button v-if="isAuthor || canAdmin" @click="doClose">关闭PR</el-button>
            <el-button type="primary" plain :icon="Bot" :loading="aiRunning" @click="startAiReview">AI 初审</el-button>
          </template>
          <span v-if="!canMerge && canDevelop" class="muted">需最新审核结论为"通过"后才能合并</span>
        </div>
        <div v-else-if="(isAuthor || canAdmin) && (pr.status === 'CLOSED' || pr.status === 'REJECTED')" class="flex pr-actions">
          <el-button @click="doReopen">重新打开</el-button>
        </div>
        <div v-if="pr.mergeSha" class="muted mt-8">
          合并提交:
          <router-link :to="`/repo/${repoId}/commit/${pr.mergeSha}`" class="mono">{{ pr.mergeSha.slice(0, 10) }}</router-link>
          <el-button size="small" text :icon="Copy" title="复制完整 SHA" @click="copySha" />
        </div>
      </div>

      <div v-if="aiVisible" class="card ai-panel">
        <div class="flex">
          <el-tag type="primary" effect="dark" size="small">AI 初审</el-tag>
          <span class="muted">{{ aiRunning ? 'AI 助教正在评审…' : (aiError ? '评审失败：' + aiError : '评审过程') }}</span>
          <div class="spacer"></div>
          <el-button v-if="!aiRunning" size="small" text @click="aiVisible = false">收起</el-button>
        </div>
        <div v-if="aiSteps.length" class="ai-steps">
          <div v-for="(s, i) in aiSteps" :key="i" class="ai-step">
            <el-tag size="small" effect="plain" class="mono">{{ s.name }}</el-tag>
            <span class="muted">{{ s.type === 'tool_call' ? '调用工具' : '工具返回' }}</span>
            <span class="muted mono ellipsis">{{ s.type === 'tool_call' ? s.args : s.result }}</span>
          </div>
        </div>
        <pre v-if="aiText" class="ai-text">{{ aiText }}</pre>
      </div>

      <el-tabs v-model="tab">
        <el-tab-pane :label="`讨论 (${comments.length})`" name="conv">
          <div class="card">
            <div v-for="c in generalComments" :key="c.id" class="comment">
              <div class="flex">
                <Avatar :name="c.user?.nickname" :size="22" />
                <b>{{ c.user?.nickname }}</b>
                <el-tag v-if="c.user?.username === 'codehub-ai'" size="small" type="primary" effect="dark">AI</el-tag>
                <span class="muted" :title="fmtTime(c.createdAt)">{{ timeAgo(c.createdAt) }}</span>
                <el-tag v-if="c.filePath" size="small" type="warning" effect="plain" class="mono">{{ c.filePath }}:{{ c.lineNumber }}</el-tag>
                <el-tag v-if="c.filePath && c.commitSha !== diffHeadSha" size="small" type="info" effect="plain">历史版本</el-tag>
                <div class="spacer"></div>
                <el-button v-if="canDelete(c)" size="small" text type="danger" @click="delComment(c)">删除</el-button>
              </div>
              <div class="pre-wrap mt-4">{{ c.content }}</div>
            </div>
            <el-empty v-if="!generalComments.length" description="暂无评论" :image-size="60" />
            <template v-if="canDevelop && active">
              <el-divider />
              <el-input v-model="newComment" type="textarea" :rows="3" placeholder="发表总体评论…" />
              <el-button type="primary" class="mt-8" @click="postComment">评论</el-button>
            </template>
          </div>

          <div class="card">
            <h3 class="card-title">审核记录</h3>
            <div v-for="r in pr.reviews" :key="r.id" class="comment review-row">
              <el-tag :type="r.verdict === 'APPROVED' ? 'success' : 'danger'" size="small">{{ r.verdict === 'APPROVED' ? '通过' : '拒绝' }}</el-tag>
              <Avatar :name="r.reviewer?.nickname" :size="22" class="inline-avatar" />
              <b>{{ r.reviewer?.nickname }}</b>
              <span class="muted" :title="fmtTime(r.createdAt)">{{ timeAgo(r.createdAt) }}</span>
              <div v-if="r.comment" class="pre-wrap mt-4 review-comment">{{ r.comment }}</div>
            </div>
            <el-empty v-if="!pr.reviews?.length" description="暂无审核" :image-size="60" />
          </div>

          <div class="card">
            <h3 class="card-title">动态留痕</h3>
            <el-timeline>
              <el-timeline-item v-for="e in pr.events" :key="e.id" :timestamp="fmtTime(e.createdAt)" placement="top">
                <b>{{ e.user?.nickname }}</b> {{ eventLabel[e.type] || e.type }}
                <span v-if="e.detail" class="muted"> · {{ e.detail }}</span>
              </el-timeline-item>
            </el-timeline>
          </div>
        </el-tab-pane>

        <el-tab-pane :label="`文件变更 (${diff?.fileCount ?? 0})`" name="diff">
          <div v-if="diff" class="card">
            <DiffViewer :diff="diff" :comments="comments" :can-comment="canDevelop && active"
                        :commit-sha="diff.headSha" @comment="postLineComment" />
          </div>
          <div v-else class="card">
            <el-empty description="差异加载失败（源分支可能已被删除）" :image-size="60" />
          </div>
        </el-tab-pane>
      </el-tabs>

      <el-dialog v-model="reviewVisible" :title="verdict === 'APPROVED' ? '审核通过' : '拒绝PR'" width="460px">
        <el-input v-model="reviewComment" type="textarea" :rows="3" placeholder="审核意见（可选）" />
        <template #footer>
          <el-button @click="reviewVisible = false">取消</el-button>
          <el-button :type="verdict === 'APPROVED' ? 'success' : 'danger'" @click="submitReview">提交</el-button>
        </template>
      </el-dialog>
    </template>
  </div>
</template>

<script setup>
import { computed, inject, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import Copy from '~icons/lucide/copy'
import Bot from '~icons/lucide/bot'
import { streamSSE } from '../../utils/sse'
import api from '../../api'
import { useUserStore } from '../../stores/user'
import { fmtTime, timeAgo } from '../../utils/format'
import Avatar from '../../components/Avatar.vue'
import DiffViewer from '../../components/DiffViewer.vue'

const route = useRoute()
const store = useUserStore()
const repoId = inject('repoId')
const canDevelop = inject('canDevelop')
const canAdmin = inject('canAdmin')
const reloadRepo = inject('reloadRepo')

const pr = ref(null)
const loadError = ref('')
const diff = ref(null)
const comments = ref([])
const preview = ref(null)
const tab = ref('conv')
const newComment = ref('')
const reviewVisible = ref(false)
const reviewComment = ref('')
const verdict = ref('APPROVED')

const aiRunning = ref(false)
const aiVisible = ref(false)
const aiSteps = ref([])
const aiText = ref('')
const aiError = ref('')
let aiAbort = null

const statusLabel = { OPEN: '打开', REVIEWING: '评审中', MERGED: '已合并', REJECTED: '已拒绝', CLOSED: '已关闭' }
const eventLabel = {
  CREATED: '发起了PR', COMMENTED: '发表了评论', AI_COMMENTED: '发表了 AI 初审意见', REVIEW_APPROVED: '审核通过',
  REVIEW_REJECTED: '审核拒绝', MERGED: '执行了合并', CLOSED: '关闭了PR', REOPENED: '重新打开'
}

const prId = computed(() => route.params.prId)
const active = computed(() => pr.value && ['OPEN', 'REVIEWING'].includes(pr.value.status))
const isAuthor = computed(() => pr.value?.author?.id === store.user?.id)
const diffHeadSha = computed(() => diff.value?.headSha)
const generalComments = computed(() => comments.value.filter(c => !c.filePath || c.commitSha !== diffHeadSha.value))
const canMerge = computed(() => {
  if (!active.value) return false
  if (!(isAuthor.value || canAdmin.value)) return false
  const reviews = pr.value?.reviews || []
  return reviews.length > 0 && reviews[reviews.length - 1].verdict === 'APPROVED'
})

function statusTag(s) { return { OPEN: 'success', REVIEWING: 'warning', MERGED: 'primary', REJECTED: 'danger', CLOSED: 'info' }[s] || 'info' }
function canDelete(c) { return c.user?.id === store.user?.id || canAdmin.value }

function copySha() {
  navigator.clipboard.writeText(pr.value.mergeSha)
  ElMessage.success('已复制完整 SHA')
}

async function load() {
  loadError.value = ''
  try {
    pr.value = await api.get(`/prs/${prId.value}`)
  } catch (e) {
    loadError.value = e.message || 'PR 不存在或无权访问'
    return
  }
  // 各部分独立容错：源分支被删等情况下 diff/preview 失败不影响详情与讨论展示
  try { comments.value = await api.get(`/prs/${prId.value}/comments`) } catch { comments.value = [] }
  try { diff.value = await api.get(`/prs/${prId.value}/diff`) } catch { diff.value = null }
  if (active.value) {
    try { preview.value = await api.get(`/prs/${prId.value}/merge-preview`) } catch { preview.value = null }
  }
}

function reload() { load() }

async function postComment() {
  if (!newComment.value.trim()) return ElMessage.warning('请输入评论内容')
  await api.post(`/prs/${prId.value}/comments`, { content: newComment.value })
  newComment.value = ''
  load()
}

async function postLineComment(payload) {
  await api.post(`/prs/${prId.value}/comments`, payload)
  ElMessage.success('行级评论已发表')
  load()
}

async function delComment(c) {
  await api.delete(`/prs/${prId.value}/comments/${c.id}`)
  load()
}

function reviewDialog(v) {
  verdict.value = v
  reviewComment.value = ''
  reviewVisible.value = true
}

async function submitReview() {
  await api.post(`/prs/${prId.value}/review`, { verdict: verdict.value, comment: reviewComment.value })
  ElMessage.success('审核意见已提交')
  reviewVisible.value = false
  load()
  reloadRepo()
}

async function doMerge() {
  try {
    await ElMessageBox.confirm('确认将该PR合并到目标分支？', '执行合并', { type: 'warning' })
  } catch { return }
  const sha = await api.post(`/prs/${prId.value}/merge`)
  ElMessage.success('合并成功: ' + sha.slice(0, 7))
  load()
  reloadRepo()
}

async function doClose() {
  try {
    await ElMessageBox.confirm('确认关闭该PR？', '提示', { type: 'warning' })
  } catch { return }
  await api.post(`/prs/${prId.value}/close`)
  load()
  reloadRepo()
}

async function doReopen() {
  await api.post(`/prs/${prId.value}/reopen`)
  load()
  reloadRepo()
}

async function startAiReview() {
  aiRunning.value = true
  aiVisible.value = true
  aiSteps.value = []
  aiText.value = ''
  aiError.value = ''
  aiAbort = new AbortController()
  try {
    await streamSSE(`/api/prs/${prId.value}/ai-review`, {
      method: 'POST',
      signal: aiAbort.signal,
      onEvent: (event, data) => {
        if (event === 'tool_call') aiSteps.value.push({ type: 'tool_call', name: data.name, args: data.arguments })
        else if (event === 'tool_result') aiSteps.value.push({ type: 'tool_result', name: data.name, result: data.result })
        else if (event === 'delta') aiText.value += data.text
        else if (event === 'done') {
          ElMessage.success('AI 初审完成，意见已发表到讨论区')
          load()
        } else if (event === 'error') {
          aiError.value = data.message
          ElMessage.error('AI 评审失败: ' + data.message)
        }
      }
    })
  } catch (e) {
    if (e.name !== 'AbortError') {
      aiError.value = e.message
      ElMessage.error(e.message)
    }
  } finally {
    aiRunning.value = false
  }
}

watch(prId, () => {
  if (aiAbort) aiAbort.abort()
  aiVisible.value = false
  load()
})
onMounted(load)
onBeforeUnmount(() => { if (aiAbort) aiAbort.abort() })
</script>

<style scoped>
.pr-head-row { flex-wrap: wrap; row-gap: 6px; }
.pr-title { margin: 0; font-size: 18px; overflow-wrap: anywhere; }
.pr-meta { margin-top: 8px; }
.inline-avatar { vertical-align: -5px; margin-right: 4px; }
.pr-actions { margin-top: 12px; flex-wrap: wrap; row-gap: 8px; }
.mt-4 { margin-top: 4px; }
.mt-8 { margin-top: 8px; }
.pre-wrap { white-space: pre-wrap; overflow-wrap: anywhere; }
.card > .card-title { margin-bottom: 10px; }
.comment { padding: 10px 0; border-bottom: 1px solid var(--border); }
.comment .flex { flex-wrap: wrap; row-gap: 4px; }
.review-row { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; }
.review-row .inline-avatar { margin-right: 0; }
.review-comment { width: 100%; }
.ai-steps { margin-top: 10px; display: flex; flex-direction: column; gap: 4px; }
.ai-step { display: flex; align-items: center; gap: 8px; font-size: 12px; min-width: 0; }
.ai-step .ellipsis { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; flex: 1; }
.ai-text {
  margin: 10px 0 0; padding: 10px 12px; white-space: pre-wrap; word-break: break-word;
  font-family: inherit; font-size: 13px; line-height: 1.7;
  background: rgba(255, 255, 255, 0.02); border: 1px solid var(--border); border-radius: var(--radius-sm);
}
</style>