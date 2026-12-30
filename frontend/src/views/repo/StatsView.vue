<template>
  <div v-loading="!stats && !loadError">
    <div v-if="loadError" class="card state-card">
      <h3>无法加载统计</h3>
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
        <div><h2 class="chart-title">近30天提交趋势</h2><div ref="trendEl" class="chart-box"></div></div>
        <div><h2 class="chart-title">PR 评审情况</h2><div ref="prEl" class="chart-box"></div></div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { inject, nextTick, onMounted, onUnmounted, ref } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart, PieChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import api from '../../api'

echarts.use([LineChart, PieChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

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
  const root = getComputedStyle(document.documentElement)
  const token = name => root.getPropertyValue(name).trim()
  const primaryRgb = token('--primary-rgb')
  const axisStyle = {
    axisLine: { lineStyle: { color: token('--border-bright') } },
    axisLabel: { color: token('--muted') },
    splitLine: { lineStyle: { color: token('--border') } }
  }
  const trend = trendChart = echarts.init(trendEl.value)
  trend.setOption({
    textStyle: { color: token('--muted') },
    tooltip: { trigger: 'axis', backgroundColor: token('--card'), borderColor: token('--border-bright'), textStyle: { color: token('--text') } },
    grid: { left: 40, right: 20, top: 20, bottom: 30 },
    xAxis: { type: 'category', data: stats.value.commitTrend.map(d => d.date.slice(5)), ...axisStyle },
    yAxis: { type: 'value', minInterval: 1, ...axisStyle },
    series: [{
      type: 'line', smooth: true, symbol: 'circle', symbolSize: 5,
      areaStyle: { color: {
        type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
        colorStops: [
          { offset: 0, color: `rgba(${primaryRgb}, .28)` },
          { offset: 1, color: `rgba(${primaryRgb}, 0)` }
        ]
      } },
      data: stats.value.commitTrend.map(d => d.count),
      itemStyle: { color: token('--primary-bright') }, lineStyle: { color: token('--primary'), width: 2 }
    }]
  })
  const prColors = {
    OPEN: token('--primary'),
    REVIEWING: token('--warning'),
    MERGED: token('--success-bright'),
    REJECTED: token('--danger-bright'),
    CLOSED: token('--muted')
  }
  const pr = prChart = echarts.init(prEl.value)
  pr.setOption({
    textStyle: { color: token('--muted') },
    tooltip: { trigger: 'item', backgroundColor: token('--card'), borderColor: token('--border-bright'), textStyle: { color: token('--text') } },
    legend: { bottom: 0, textStyle: { color: token('--muted') } },
    series: [{
      type: 'pie', radius: ['40%', '68%'],
      itemStyle: { borderColor: token('--bg'), borderWidth: 2 },
      data: Object.entries(stats.value.prStatus).map(([k, v]) => ({
        name: prLabel[k], value: v, itemStyle: { color: prColors[k] || token('--muted') }
      })),
      label: { formatter: '{b}: {c}', color: token('--muted') }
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
.chart-title { margin: 0 0 12px; font-size: 15px; font-weight: 600; }
.chart-box { height: 280px; }
@media (max-width: 900px) { .chart-grid { grid-template-columns: 1fr; } }
</style>