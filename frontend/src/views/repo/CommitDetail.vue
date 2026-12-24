<template>
  <div v-loading="!commit">
    <template v-if="commit">
      <div class="card">
        <div class="flex">
          <h3 style="margin:0">{{ commit.shortMessage }}</h3>
          <div class="spacer"></div>
          <el-button size="small" @click="$router.back()">返回</el-button>
        </div>
        <div class="muted" style="margin-top:8px">
          <b>{{ commit.authorName }}</b> &lt;{{ commit.authorEmail }}&gt; 提交于 {{ fmt(commit.time) }}
        </div>
        <div class="mono muted" style="margin-top:4px">commit {{ commit.sha }}</div>
        <pre v-if="commit.message !== commit.shortMessage + '\n'" class="muted" style="white-space:pre-wrap">{{ commit.message }}</pre>
      </div>
      <div class="card" v-if="diff">
        <DiffViewer :diff="diff" />
      </div>
    </template>
  </div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import api from '../../api'
import DiffViewer from '../../components/DiffViewer.vue'

const route = useRoute()
const commit = ref(null)
const diff = ref(null)

function fmt(t) { return new Date(t).toLocaleString('zh-CN', { hour12: false }) }

async function load() {
  const { repoId, sha } = route.params
  commit.value = await api.get(`/repos/${repoId}/code/commits/${sha}`)
  diff.value = await api.get(`/repos/${repoId}/code/commits/${sha}/diff`)
}

watch(() => route.params.sha, load)
onMounted(load)
</script>