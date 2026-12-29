<template>
  <div v-loading="!stats && !loadError">
    <div v-if="loadError" class="card" style="max-width:520px;margin:60px auto;text-align:center;padding:32px">
      <h3 style="margin-top:0">无法加载统计</h3>
      <p class="muted">{{ loadError }}</p>
      <el-button type="primary" @click="reload">重试</el-button>
    </div>
    <template v-if="stats">
      <div class="stat-strip">
        <div class="stat-item"><div><div class="stat-num">{{ stats.totalCommits }}</div><div class="stat-label">总提交数</div></div></div>
        <div class="stat-item"><div><div class="stat-num">{{ stats.authorCount }}</div><div class="stat-label">贡献者</div></div></div>
        <div class="stat-item"><div><div class="stat-num">{{ stats.branchCount }} / {{ stats.tagCount }}</div><div class="stat-label">分支 / 标签</div></div></div>
        <div class="stat-item"><div><div class="stat-num">{{ stats.openIssues }}</div><div class="stat-label">打开的任务</div></div></div>
      </div>
      <div class="chart-grid">
        <div><h4 class="chart-title">近30天提交趋势</h4><div ref="trendEl" style="height:280px"></div></div>
        <div><h4 class="chart-title">PR 评审情况</h4><div ref="prEl" style="height:280px"></div></div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { inject, nextTick, onMounted, onUnmounted, ref } from 'vue'
import * as echarts from 'echarts'
import api from '../../api'

const repoId = inject('repoId')
const stats = ref(null)
const loadError = ref('')
const trendEl = ref(null)
const prEl = ref(null)
const prLabel = { OPEN: '打开', REVIEWING: '评审中', MERGED: '已合并', REJECTED: '已拒绝', CLOSED: '已关闭' }
let trendChart = null
let prChart = null
function onResize() { trendChart?.resize(); prChart?.resize() }

async function reload() {
  loadError.value = ''
  stats.value = null
  try {
    await load()
  } catch (e) {
    loadError.value = e.message || '统计数据加载失败'
  }
}

async function load() {
  stats.value = await api.get(`/repos/${repoId.value}/stats`)
  await nextTick()
  const axisStyle = {
    axisLine: { lineStyle: { color: '#2c3547' } },
    axisLabel: { color: '#8b949e' },
    splitLine: { lineStyle: { color: '#1f2633' } }
  }
  const trend = trendChart = echarts.init(trendEl.value)
  trend.setOption({
    textStyle: { color: '#8b949e' },
    tooltip: { trigger: 'axis', backgroundColor: '#131722', borderColor: '#2c3547', textStyle: { color: '#e6edf3' } },
    grid: { left: 40, right: 20, top: 20, bottom: 30 },
    xAxis: { type: 'category', data: stats.value.commitTrend.map(d => d.date.slice(5)), ...axisStyle },
    yAxis: { type: 'value', minInterval: 1, ...axisStyle },
    series: [{
      type: 'line', smooth: true, symbol: 'circle', symbolSize: 5,
      areaStyle: { color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
        { offset: 0, color: 'rgba(99,102,241,.35)' }, { offset: 1, color: 'rgba(99,102,241,0)' }
      ]) },
      data: stats.value.commitTrend.map(d => d.count),
      itemStyle: { color: '#818cf8' }, lineStyle: { color: '#6366f1', width: 2 }
    }]
  })
  const pr = prChart = echarts.init(prEl.value)
  pr.setOption({
    color: ['#4ade80', '#fbbf24', '#818cf8', '#f87171', '#6b7280'],
    textStyle: { color: '#8b949e' },
    tooltip: { trigger: 'item', backgroundColor: '#131722', borderColor: '#2c3547', textStyle: { color: '#e6edf3' } },
    legend: { bottom: 0, textStyle: { color: '#8b949e' } },
    series: [{
      type: 'pie', radius: ['40%', '68%'],
      itemStyle: { borderColor: '#0b0e14', borderWidth: 2 },
      data: Object.entries(stats.value.prStatus).map(([k, v]) => ({ name: prLabel[k], value: v })),
      label: { formatter: '{b}: {c}', color: '#8b949e' }
    }]
  })
  window.addEventListener('resize', onResize)
}

onMounted(reload)

onUnmounted(() => {
  window.removeEventListener('resize', onResize)
  trendChart?.dispose()
  prChart?.dispose()
})
</script>

<style scoped>
.chart-grid { display: grid; grid-template-columns: 1.4fr 1fr; gap: 28px; }
.chart-title { margin: 0 0 12px; }
@media (max-width: 900px) { .chart-grid { grid-template-columns: 1fr; } }
</style>