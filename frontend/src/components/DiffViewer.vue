<template>
  <div class="diff-wrap">
    <div class="flex" style="margin-bottom:10px">
      <span class="muted">{{ diff.fileCount }} 个文件变更</span>
      <el-tag type="success" size="small">+{{ diff.additions }}</el-tag>
      <el-tag type="danger" size="small">-{{ diff.deletions }}</el-tag>
      <div class="spacer"></div>
      <slot name="toolbar"></slot>
    </div>
    <el-empty v-if="!diff.files?.length" description="没有差异" />
    <div v-for="f in diff.files" :key="f.newPath || f.oldPath" class="diff-file">
      <div class="diff-file-header">
        <el-tag size="small" :type="changeTag(f.changeType)">{{ changeLabel[f.changeType] || f.changeType }}</el-tag>
        <span class="mono">{{ f.newPath || f.oldPath }}</span>
        <span v-if="f.changeType === 'RENAME'" class="muted mono">← {{ f.oldPath }}</span>
        <div class="spacer"></div>
        <span class="muted">+{{ f.additions }} -{{ f.deletions }}</span>
      </div>
      <table class="diff-table">
        <template v-for="(h, hi) in f.hunks" :key="hi">
          <tr class="diff-hunk"><td colspan="3">@@ -{{ h.oldStart }},{{ h.oldCount }} +{{ h.newStart }},{{ h.newCount }} @@</td></tr>
          <template v-for="(line, li) in h.lines" :key="li">
            <tr :class="lineClass(line.type)">
              <td class="diff-ln" :class="{ 'ln-click': canComment && line.newLine == null && line.oldLine != null }"
                  @click="onLineClick(f, line, 'old')">{{ line.oldLine ?? '' }}</td>
              <td class="diff-ln" :class="{ 'ln-click': canComment && line.newLine != null }"
                  @click="onLineClick(f, line, 'new')">{{ line.newLine ?? '' }}</td>
              <td>{{ (line.type === 'ADD' ? '+' : line.type === 'DELETE' ? '-' : ' ') + line.text }}</td>
            </tr>
            <tr v-if="commentsFor(f, line).length">
              <td colspan="3" class="line-comments">
                <div v-for="c in commentsFor(f, line)" :key="c.id" style="margin-bottom:6px">
                  <Avatar :name="c.user?.nickname" :size="20" style="vertical-align:-5px;margin-right:6px" />
                  <b>{{ c.user?.nickname }}</b>
                  <span class="muted" style="margin-left:6px" :title="fmtTime(c.createdAt)">{{ timeAgo(c.createdAt) }}</span>
                  <div>{{ c.content }}</div>
                </div>
              </td>
            </tr>
          </template>
        </template>
      </table>
    </div>

    <el-dialog v-model="dialogVisible" title="行级评论" width="480px">
      <div class="muted mono" style="margin-bottom:8px">{{ target?.path }} : {{ target?.line }}</div>
      <el-input v-model="commentText" type="textarea" :rows="3" placeholder="写下你的评审意见…" />
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitComment">发表</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import { fmtTime, timeAgo } from '../utils/format'
import Avatar from './Avatar.vue'

const props = defineProps({
  diff: { type: Object, required: true },
  comments: { type: Array, default: () => [] },
  canComment: { type: Boolean, default: false },
  commitSha: { type: String, default: null }
})
const emit = defineEmits(['comment'])

const changeLabel = { ADD: '新增', MODIFY: '修改', DELETE: '删除', RENAME: '重命名', COPY: '复制' }
const dialogVisible = ref(false)
const commentText = ref('')
const submitting = ref(false)
const target = ref(null)

function changeTag(t) { return { ADD: 'success', DELETE: 'danger', MODIFY: 'warning', RENAME: 'info' }[t] || 'info' }
function lineClass(t) { return { ADD: 'diff-add', DELETE: 'diff-del' }[t] || '' }

function commentsFor(f, line) {
  const path = f.newPath || f.oldPath
  // 只渲染锚定在当前diff版本的评论；历史版本评论在讨论区展示，避免行号错位
  const mine = props.comments.filter(c => c.filePath === path && c.commitSha === props.commitSha)
  if (line.type === 'DELETE') {
    return mine.filter(c => c.side === 'OLD' && c.lineNumber === line.oldLine)
  }
  if (line.newLine == null) return []
  return mine.filter(c => c.side !== 'OLD' && c.lineNumber === line.newLine)
}

function onLineClick(f, line, side) {
  if (!props.canComment) return
  if (side === 'old' && line.newLine != null) return
  const ln = side === 'new' ? line.newLine : line.oldLine
  if (ln == null) return
  target.value = { path: f.newPath || f.oldPath, line: ln, side: side === 'old' ? 'OLD' : 'NEW' }
  commentText.value = ''
  dialogVisible.value = true
}

async function submitComment() {
  if (!commentText.value.trim()) return ElMessage.warning('请输入评论内容')
  submitting.value = true
  try {
    emit('comment', {
      content: commentText.value,
      filePath: target.value.path,
      lineNumber: target.value.line,
      side: target.value.side,
      commitSha: props.commitSha
    })
    dialogVisible.value = false
  } finally { submitting.value = false }
}
</script>