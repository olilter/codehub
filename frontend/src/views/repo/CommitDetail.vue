<template>
  <div v-loading="!commit">
    <template v-if="commit">
      <div class="card">
        <div class="flex">
          <h2 class="commit-title">{{ commit.shortMessage }}</h2>
          <div class="spacer"></div>
          <el-button size="small" @click="$router.back()">返回</el-button>
        </div>
        <div class="muted" style="margin-top:8px">
          <b>{{ commit.authorName }}</b> &lt;{{ commit.authorEmail }}&gt; 提交于 {{ fmt(commit.time) }}
        </div>
        <div class="mono muted" style="margin-top:4px">commit {{ commit.sha }}</div>
        <pre v-if="commit.message !== commit.shortMessage + '\n'" class="muted" style="white-space:pre-wrap">{{ commit.message }}</pre>
      </div>
      <div v-if="diff" class="card">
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
import { fmtTime as fmt } from '../../utils/format'

const route = useRoute()
const commit = ref(null)
const diff = ref(null)

async function load() {
  const { repoId, sha } = route.params
  try {
    commit.value = await api.get(`/repos/${repoId}/code/commits/${sha}`)
    diff.value = await api.get(`/repos/${repoId}/code/commits/${sha}/diff`)
  } catch { /* 错误提示由 api 拦截器统一处理 */ }
}

watch(() => route.params.sha, load)
onMounted(load)
</script>

<style scoped>
.commit-title { margin: 0; font-size: 18px; overflow-wrap: anywhere; }
</style>