<template>
  <div v-loading="!stats">
    <template v-if="stats">
      <el-row :gutter="16">
        <el-col :span="6"><div class="card"><el-statistic title="总提交数" :value="stats.totalCommits" /></div></el-col>
        <el-col :span="6"><div class="card"><el-statistic title="贡献者" :value="stats.authorCount" /></div></el-col>
        <el-col :span="6"><div class="card"><el-statistic title="分支 / 标签" :value="`${stats.branchCount} / ${stats.tagCount}`" /></div></el-col>
        <el-col :span="6"><div class="card"><el-statistic title="打开的任务" :value="stats.openIssues" /></div></el-col>
      </el-row>
      <el-row :gutter="16">
        <el-col :span="14"><div class="card"><h4 style="margin-top:0">近30天提交趋势</h4><div ref="trendEl" style="height:280px"></div></div></el-col>
        <el-col :span="10"><div class="card"><h4 style="margin-top:0">PR 评审情况</h4><div ref="prEl" style="height:280px"></div></div></el-col>
      </el-row>
    </template>
  </div>
</template>

<script setup>
import { inject, nextTick, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import api from '../../api'

const repoId = inject('repoId')
const stats = ref(null)
const trendEl = ref(null)
const prEl = ref(null)
const prLabel = { OPEN: '打开', REVIEWING: '评审中', MERGED: '已合并', REJECTED: '已拒绝', CLOSED: '已关闭' }

onMounted(async () => {
  stats.value = await api.get(`/repos/${repoId.value}/stats`)
  await nextTick()
  const axisStyle = {
    axisLine: { lineStyle: { color: '#2c3547' } },
    axisLabel: { color: '#8b949e' },
    splitLine: { lineStyle: { color: '#1f2633' } }
  }
  const trend = echarts.init(trendEl.value)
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
  const pr = echarts.init(prEl.value)
  pr.setOption({
    color: ['#4ade80', '#fbbf24', '#818cf8', '#f87171', '#6b7280'],
    textStyle: { color: '#8b949e' },
    tooltip: { trigger: 'item', backgroundColor: '#131722', borderColor: '#2c3547', textStyle: { color: '#e6edf3' } },
    legend: { bottom: 0, textStyle: { color: '#8b949e' } },
    series: [{
      type: 'pie', radius: ['40%', '68%'],
      itemStyle: { borderColor: '#131722', borderWidth: 2 },
      data: Object.entries(stats.value.prStatus).map(([k, v]) => ({ name: prLabel[k], value: v })),
      label: { formatter: '{b}: {c}', color: '#8b949e' }
    }]
  })
  window.addEventListener('resize', () => { trend.resize(); pr.resize() })
})
</script>