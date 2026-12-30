<template>
  <div>
    <div class="card"
         @dragover.prevent="onDragOver"
         @dragenter.prevent="onDragOver"
         @dragleave="onDragLeave"
         @drop.prevent="onDrop">
      <div class="flex code-toolbar">
        <el-select v-model="curRef" class="ref-select" filterable aria-label="选择分支或标签" @change="onRefChange">
          <el-option-group label="分支">
            <el-option v-for="b in branches" :key="'b'+b.name" :label="b.name" :value="b.name" />
          </el-option-group>
          <el-option-group label="标签">
            <el-option v-for="t in tags" :key="'t'+t.name" :label="t.name" :value="t.name" />
          </el-option-group>
        </el-select>
        <el-breadcrumb separator="/">
          <el-breadcrumb-item><a href="javascript:;" @click="goPath('')">根目录</a></el-breadcrumb-item>
          <el-breadcrumb-item v-for="(seg, i) in pathSegs" :key="i">
            <a href="javascript:;" @click="goPath(pathSegs.slice(0, i + 1).join('/'))">{{ seg }}</a>
          </el-breadcrumb-item>
        </el-breadcrumb>
        <div class="spacer"></div>
        <template v-if="canWrite">
          <el-button size="small" :icon="Upload" @click="pickFiles">上传文件</el-button>
          <el-button size="small" :icon="FilePlus" @click="openCreate">新建文件</el-button>
        </template>
        <el-tooltip v-else-if="canDevelop" placement="top"
                    content="标签与历史版本是只读快照，请切换到分支后再提交">
          <span><el-button size="small" :icon="Upload" disabled>上传文件</el-button></span>
        </el-tooltip>
        <router-link to="/guide#workflow" class="muted guide-tip">怎么把代码弄到自己电脑？</router-link>
      </div>

      <div v-if="dragging" class="drop-hint">松手即上传到 {{ path || '根目录' }}</div>

      <div v-if="lastCommit" class="commit-hint">
        <span>已提交 <b class="mono">{{ lastCommit }}</b> · 若已 clone 到本地，执行 <code class="mono">git pull</code> 获取这次改动</span>
        <div class="spacer"></div>
        <el-button size="small" text :icon="Copy" @click="copyPull">复制命令</el-button>
        <el-button size="small" text :icon="X" aria-label="关闭提示" title="关闭提示" @click="lastCommit = ''" />
      </div>

      <input ref="fileInput" type="file" multiple class="hidden-file-input" aria-hidden="true" tabindex="-1" @change="onFilesPicked" />

      <el-table v-if="!file" v-loading="loading" :data="entries" empty-text="空仓库或空目录" @row-click="onRow">
        <el-table-column label="名称" min-width="200">
          <template #default="{ row }">
            <span class="entry-name">
              <el-icon><Folder v-if="row.type==='dir'" /><File v-else /></el-icon>
              {{ row.name }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="大小" width="90">
          <template #default="{ row }"><span class="muted">{{ row.type === 'dir' ? '-' : fmtSize(row.size) }}</span></template>
        </el-table-column>
      </el-table>

      <div v-else>
        <div class="flex file-bar">
          <b class="mono">{{ file.path }}</b>
          <span class="muted">{{ fmtSize(file.size) }}</span>
          <div class="spacer"></div>
          <template v-if="canWrite">
            <el-button v-if="!file.binary" size="small" :icon="Pencil" @click="openEdit">编辑</el-button>
            <el-button size="small" :icon="Trash" @click="doDelete">删除</el-button>
          </template>
          <el-button size="small" @click="file = null; loadTree()">返回目录</el-button>
        </div>
        <div v-if="file.binary" class="muted">二进制文件，暂不支持预览</div>
        <pre v-else class="code-view"><code v-html="highlighted"></code></pre>
      </div>
    </div>

    <el-dialog v-model="uploadOpen" title="上传文件" width="540px">
      <div class="muted" style="margin-bottom:10px">
        提交到 <span class="mono">{{ curRef }}</span> 的 {{ path || '根目录' }}
      </div>
      <div class="up-list">
        <div v-for="(p, i) in pendingFiles" :key="p.path + i" class="up-item">
          <el-icon><File /></el-icon>
          <span class="mono up-path">{{ p.path }}</span>
          <div class="spacer"></div>
          <span class="muted">{{ fmtSize(p.file.size) }}</span>
          <el-button size="small" text :icon="Trash" @click="pendingFiles.splice(i, 1)" />
        </div>
      </div>
      <el-input v-model="commitMsg" placeholder="提交说明" maxlength="200" style="margin-top:12px" />
      <div class="muted" style="margin-top:8px">上传即一次提交（commit），直接写入仓库，无需先 clone 到本地再 push。</div>
      <template #footer>
        <el-button @click="uploadOpen = false">取消</el-button>
        <el-button type="primary" :loading="committing" :disabled="!pendingFiles.length" @click="submitUpload">提交</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editOpen" :title="editIsNew ? '新建文件' : '编辑文件'" width="660px">
      <el-input v-model="editPath" :disabled="!editIsNew" placeholder="文件路径，例如 docs/note.md" />
      <el-input v-model="editContent" type="textarea" :rows="12" placeholder="文件内容"
                class="mono-input" style="margin-top:10px" />
      <el-input v-model="commitMsg" placeholder="提交说明" maxlength="200" style="margin-top:10px" />
      <div class="muted" style="margin-top:8px">保存即一次提交（commit），可在提交历史与提交图谱中看到这次改动。</div>
      <template #footer>
        <el-button @click="editOpen = false">取消</el-button>
        <el-button type="primary" :loading="committing" @click="submitEdit">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, inject, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import Folder from '~icons/lucide/folder'
import File from '~icons/lucide/file'
import Upload from '~icons/lucide/upload'
import FilePlus from '~icons/lucide/file-plus'
import Pencil from '~icons/lucide/pencil'
import Trash from '~icons/lucide/trash'
import Copy from '~icons/lucide/copy'
import X from '~icons/lucide/x'
import hljs from 'highlight.js/lib/core'
import javascript from 'highlight.js/lib/languages/javascript'
import typescript from 'highlight.js/lib/languages/typescript'
import json from 'highlight.js/lib/languages/json'
import xml from 'highlight.js/lib/languages/xml'
import css from 'highlight.js/lib/languages/css'
import scss from 'highlight.js/lib/languages/scss'
import bash from 'highlight.js/lib/languages/bash'
import shell from 'highlight.js/lib/languages/shell'
import python from 'highlight.js/lib/languages/python'
import java from 'highlight.js/lib/languages/java'
import sql from 'highlight.js/lib/languages/sql'
import markdown from 'highlight.js/lib/languages/markdown'
import yaml from 'highlight.js/lib/languages/yaml'
import properties from 'highlight.js/lib/languages/properties'
import diff from 'highlight.js/lib/languages/diff'
import dockerfile from 'highlight.js/lib/languages/dockerfile'
import c from 'highlight.js/lib/languages/c'
import cpp from 'highlight.js/lib/languages/cpp'
import go from 'highlight.js/lib/languages/go'
import rust from 'highlight.js/lib/languages/rust'
import 'highlight.js/styles/github-dark.css'
import api from '../../api'

hljs.registerLanguage('javascript', javascript)
hljs.registerLanguage('typescript', typescript)
hljs.registerLanguage('json', json)
hljs.registerLanguage('xml', xml)
hljs.registerLanguage('css', css)
hljs.registerLanguage('scss', scss)
hljs.registerLanguage('bash', bash)
hljs.registerLanguage('shell', shell)
hljs.registerLanguage('python', python)
hljs.registerLanguage('java', java)
hljs.registerLanguage('sql', sql)
hljs.registerLanguage('markdown', markdown)
hljs.registerLanguage('yaml', yaml)
hljs.registerLanguage('properties', properties)
hljs.registerLanguage('diff', diff)
hljs.registerLanguage('dockerfile', dockerfile)
hljs.registerLanguage('c', c)
hljs.registerLanguage('cpp', cpp)
hljs.registerLanguage('go', go)
hljs.registerLanguage('rust', rust)

const EXT_LANG = {
  vue: 'xml', jsx: 'javascript', tsx: 'typescript', mjs: 'javascript', cjs: 'javascript',
  html: 'xml', htm: 'xml', svg: 'xml', yml: 'yaml', md: 'markdown',
  sh: 'bash', zsh: 'bash', h: 'c', hpp: 'cpp', cc: 'cpp', cxx: 'cpp', jsonc: 'json'
}

const repo = inject('repo')
const repoId = inject('repoId')
const canDevelop = inject('canDevelop')
const route = useRoute()
const curRef = ref('')
const path = ref('')
const entries = ref([])
const branches = ref([])
const tags = ref([])
const file = ref(null)
const loading = ref(false)

const fileInput = ref(null)
const dragging = ref(false)
const uploadOpen = ref(false)
const editOpen = ref(false)
const editIsNew = ref(true)
const editPath = ref('')
const editContent = ref('')
const commitMsg = ref('')
const committing = ref(false)
const pendingFiles = ref([])
const lastCommit = ref('')

const pathSegs = computed(() => path.value ? path.value.split('/') : [])
// 标签与历史提交是只读快照，只有分支头能接受新提交
const canWrite = computed(() => canDevelop.value && branches.value.some(b => b.name === curRef.value))
const highlighted = computed(() => {
  if (!file.value || file.value.binary) return ''
  const rawExt = file.value.path.split('.').pop()?.toLowerCase()
  const lang = EXT_LANG[rawExt] || rawExt
  try {
    if (lang && hljs.getLanguage(lang)) return hljs.highlight(file.value.content, { language: lang }).value
    return hljs.highlightAuto(file.value.content).value
  } catch { return escapeHtml(file.value.content) }
})

function escapeHtml(s) { return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;') }
function fmtSize(n) { return n > 1024 ? (n / 1024).toFixed(1) + ' KB' : n + ' B' }
function joinPath(dir, name) { return dir ? dir + '/' + name : name }

async function loadRefs() {
  branches.value = await api.get(`/repos/${repoId.value}/code/branches`)
  tags.value = await api.get(`/repos/${repoId.value}/code/tags`)
  if (!curRef.value) curRef.value = repo.value?.defaultBranch || 'master'
}

async function loadTree() {
  loading.value = true
  try {
    entries.value = await api.get(`/repos/${repoId.value}/code/tree`, { params: { ref: curRef.value, path: path.value } })
  } catch { entries.value = [] } finally { loading.value = false }
}

async function onRow(row) {
  lastCommit.value = ''
  if (row.type === 'dir') {
    path.value = row.path
    file.value = null
    loadTree()
  } else {
    try {
      file.value = await api.get(`/repos/${repoId.value}/code/blob`, { params: { ref: curRef.value, path: row.path } })
    } catch { file.value = null }
  }
}

function goPath(p) {
  lastCommit.value = ''
  path.value = p
  file.value = null
  loadTree()
}

function onRefChange() {
  lastCommit.value = ''
  file.value = null
  loadTree()
}

// ---------- 网页提交 ----------

function pickFiles() { fileInput.value.click() }

function onFilesPicked(e) {
  const list = Array.from(e.target.files || [])
  e.target.value = '' // 允许再次选择同一文件
  if (list.length) openUpload(list)
}

function onDragOver() { if (canWrite.value) dragging.value = true }

function onDragLeave(e) {
  if (!e.currentTarget.contains(e.relatedTarget)) dragging.value = false
}

function onDrop(e) {
  dragging.value = false
  if (!canWrite.value) return
  const list = Array.from(e.dataTransfer.files || [])
  if (list.length) openUpload(list)
}

function openUpload(list) {
  pendingFiles.value = list.map(f => ({ file: f, path: joinPath(path.value, f.name) }))
  commitMsg.value = list.length === 1 ? `上传 ${list[0].name}` : `上传 ${list.length} 个文件`
  uploadOpen.value = true
}

function openCreate() {
  editIsNew.value = true
  editPath.value = path.value ? path.value + '/' : ''
  editContent.value = ''
  commitMsg.value = '新建文件'
  editOpen.value = true
}

function openEdit() {
  editIsNew.value = false
  editPath.value = file.value.path
  editContent.value = file.value.content
  commitMsg.value = `更新 ${file.value.path}`
  editOpen.value = true
}

async function postCommit(fd) {
  committing.value = true
  try {
    return await api.post(`/repos/${repoId.value}/code/commit`, fd)
  } finally { committing.value = false }
}

function afterCommit(c) {
  lastCommit.value = c.shortSha
  ElMessage.success(`已提交 ${c.shortSha}`)
  loadTree()
}

function copyPull() {
  navigator.clipboard.writeText('git pull')
  ElMessage.success('已复制 git pull')
}

async function submitUpload() {
  const fd = new FormData()
  fd.append('branch', curRef.value)
  fd.append('message', commitMsg.value)
  fd.append('dir', path.value)
  pendingFiles.value.forEach(p => fd.append('files', p.file, p.file.name))
  const c = await postCommit(fd)
  uploadOpen.value = false
  afterCommit(c)
}

async function submitEdit() {
  const full = editPath.value.trim()
  if (!full) return ElMessage.warning('请填写文件路径')
  const idx = full.lastIndexOf('/')
  const fd = new FormData()
  fd.append('branch', curRef.value)
  fd.append('message', commitMsg.value)
  fd.append('dir', idx < 0 ? '' : full.slice(0, idx))
  fd.append('files', new Blob([editContent.value], { type: 'text/plain' }), idx < 0 ? full : full.slice(idx + 1))
  const c = await postCommit(fd)
  editOpen.value = false
  if (file.value) {
    file.value = await api.get(`/repos/${repoId.value}/code/blob`, { params: { ref: curRef.value, path: full } })
  }
  afterCommit(c)
}

async function doDelete() {
  const target = file.value.path
  try {
    await ElMessageBox.confirm(`确认删除 ${target}？删除同样会产生一次提交，历史版本仍可找回。`, '删除文件', { type: 'warning' })
  } catch { return }
  const fd = new FormData()
  fd.append('branch', curRef.value)
  fd.append('message', `删除 ${target}`)
  fd.append('deletes', target)
  const c = await postCommit(fd)
  file.value = null
  afterCommit(c)
}

watch(repo, r => { if (r && !curRef.value) curRef.value = r.defaultBranch })
onMounted(async () => {
  // 支持 ?ref=分支/标签/提交sha 定位版本，?file=路径 直接打开文件
  if (route.query.ref) curRef.value = String(route.query.ref)
  if (route.query.path) path.value = String(route.query.path)
  try {
    await loadRefs()
    loadTree()
    if (route.query.file) {
      try {
        file.value = await api.get(`/repos/${repoId.value}/code/blob`, { params: { ref: curRef.value, path: String(route.query.file) } })
      } catch { /* 该版本下文件不存在 */ }
    }
  } catch { /* 错误提示由 api 拦截器统一处理 */ }
})
</script>

<style scoped>
.code-toolbar { margin-bottom: 12px; flex-wrap: wrap; }
.ref-select { width: 220px; }
.guide-tip { font-size: 12.5px; }
.hidden-file-input { display: none; }
.entry-name { cursor: pointer; }
.entry-name .el-icon { vertical-align: -2px; }
.file-bar { margin-bottom: 8px; flex-wrap: wrap; }
.drop-hint {
  border: 1px dashed var(--primary-bright); border-radius: var(--radius-md);
  padding: 14px; margin-bottom: 12px; text-align: center;
  color: var(--primary-bright); background: rgba(var(--primary-rgb), .08);
}
.commit-hint {
  display: flex; align-items: center; gap: 8px; flex-wrap: wrap;
  padding: 7px 12px; margin-bottom: 12px;
  border: 1px solid var(--border); border-radius: var(--radius-md);
  background: var(--bg-soft); color: var(--muted); font-size: 12.5px;
}
.commit-hint code { color: var(--text); }
.up-list { max-height: 240px; overflow: auto; }
.up-item { display: flex; align-items: center; gap: 8px; padding: 6px 0; border-bottom: 1px solid var(--border); }
.up-path { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.mono-input :deep(textarea) { font-family: var(--font-mono); font-size: 13px; }
@media (max-width: 520px) {
  .ref-select { width: 100%; }
  .code-toolbar .spacer { display: none; }
}
</style>