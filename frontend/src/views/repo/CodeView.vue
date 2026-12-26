<template>
  <div>
    <div class="card">
      <div class="flex" style="margin-bottom:12px">
        <el-select v-model="curRef" style="width:220px" filterable @change="onRefChange">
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
        <router-link to="/guide#workflow" class="muted" style="font-size:12.5px">怎么把代码弄到自己电脑？</router-link>
        <span class="muted mono">{{ curRef }}</span>
      </div>

      <el-table v-if="!file" :data="entries" v-loading="loading" empty-text="空仓库或空目录" @row-click="onRow">
        <el-table-column label="名称" min-width="300">
          <template #default="{ row }">
            <span style="cursor:pointer">
              <el-icon style="vertical-align:-2px"><Folder v-if="row.type==='dir'" /><File v-else /></el-icon>
              {{ row.name }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="大小" width="120">
          <template #default="{ row }"><span class="muted">{{ row.type === 'dir' ? '-' : fmtSize(row.size) }}</span></template>
        </el-table-column>
      </el-table>

      <div v-else>
        <div class="flex" style="margin-bottom:8px">
          <b class="mono">{{ file.path }}</b>
          <span class="muted">{{ fmtSize(file.size) }}</span>
          <div class="spacer"></div>
          <el-button size="small" @click="file = null; loadTree()">返回目录</el-button>
        </div>
        <div v-if="file.binary" class="muted">二进制文件，暂不支持预览</div>
        <pre v-else class="code-view"><code v-html="highlighted"></code></pre>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, inject, onMounted, ref, watch } from 'vue'
import Folder from '~icons/lucide/folder'
import File from '~icons/lucide/file'
import hljs from 'highlight.js'
import 'highlight.js/styles/github-dark.css'
import api from '../../api'

const repo = inject('repo')
const repoId = inject('repoId')
const curRef = ref('')
const path = ref('')
const entries = ref([])
const branches = ref([])
const tags = ref([])
const file = ref(null)
const loading = ref(false)

const pathSegs = computed(() => path.value ? path.value.split('/') : [])
const highlighted = computed(() => {
  if (!file.value || file.value.binary) return ''
  const ext = file.value.path.split('.').pop()
  try {
    if (hljs.getLanguage(ext)) return hljs.highlight(file.value.content, { language: ext }).value
    return hljs.highlightAuto(file.value.content).value
  } catch { return escapeHtml(file.value.content) }
})

function escapeHtml(s) { return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;') }
function fmtSize(n) { return n > 1024 ? (n / 1024).toFixed(1) + ' KB' : n + ' B' }

async function loadRefs() {
  branches.value = await api.get(`/repos/${repoId.value}/code/branches`)
  tags.value = await api.get(`/repos/${repoId.value}/code/tags`)
  if (!curRef.value) curRef.value = repo.value?.defaultBranch || 'master'
}

async function loadTree() {
  loading.value = true
  try {
    entries.value = await api.get(`/repos/${repoId.value}/code/tree`, { params: { ref: curRef.value, path: path.value } })
  } finally { loading.value = false }
}

async function onRow(row) {
  if (row.type === 'dir') {
    path.value = row.path
    file.value = null
    loadTree()
  } else {
    file.value = await api.get(`/repos/${repoId.value}/code/blob`, { params: { ref: curRef.value, path: row.path } })
  }
}

function goPath(p) {
  path.value = p
  file.value = null
  loadTree()
}

function onRefChange() {
  file.value = null
  loadTree()
}

watch(repo, r => { if (r && !curRef.value) curRef.value = r.defaultBranch })
onMounted(async () => {
  await loadRefs()
  loadTree()
})
</script>