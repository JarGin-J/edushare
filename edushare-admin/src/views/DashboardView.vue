<template>
  <div class="page">
    <div class="page-header">
      <span class="page-title">统计概览</span>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>
    <el-row :gutter="16">
      <el-col v-for="item in cards" :key="item.label" :xs="12" :sm="8" :md="6" style="margin-bottom:16px">
        <div class="stat-card">
          <div class="label">{{ item.label }}</div>
          <div class="value">{{ item.value }}</div>
        </div>
      </el-col>
    </el-row>
    <el-row :gutter="16">
      <el-col :xs="24" :md="16">
        <div class="chart-card">
          <div class="chart-title">近 7 日新增趋势</div>
          <div ref="trendRef" style="height:300px"></div>
        </div>
      </el-col>
      <el-col :xs="24" :md="8">
        <div class="chart-card">
          <div class="chart-title">学校用户分布 TOP 10</div>
          <div ref="schoolRef" style="height:300px"></div>
        </div>
      </el-col>
    </el-row>
    <el-row :gutter="16">
      <el-col :xs="24" :md="12">
        <div class="chart-card">
          <div class="chart-title">笔记审核状态分布</div>
          <div ref="auditRef" style="height:280px"></div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, nextTick } from 'vue'
import * as echarts from 'echarts'
import { api } from '../api'

const loading = ref(false)
const data = ref({})
const trendRef = ref()
const schoolRef = ref()
const auditRef = ref()

const cards = computed(() => [
  { label: '用户总数', value: data.value.userCount ?? 0 },
  { label: '认证用户', value: data.value.certifiedUserCount ?? 0 },
  { label: '笔记总数', value: data.value.noteCount ?? 0 },
  { label: '校园帖子', value: data.value.campusPostCount ?? 0 },
  { label: '待审核数', value: data.value.pendingAuditCount ?? 0 },
  { label: '今日新增用户', value: data.value.todayNewUsers ?? 0 },
  { label: '今日新增笔记', value: data.value.todayNewNotes ?? 0 },
  { label: '今日新增帖子', value: data.value.todayNewPosts ?? 0 }
])

function renderCharts() {
  const d = data.value
  if (trendRef.value) {
    const labels = (d.userTrend || []).map(x => x.label)
    echarts.init(trendRef.value).setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['新增用户', '新增笔记', '新增帖子'] },
      grid: { left: 40, right: 20, bottom: 30, top: 40 },
      xAxis: { type: 'category', data: labels },
      yAxis: { type: 'value' },
      series: [
        { name: '新增用户', type: 'line', smooth: true, data: (d.userTrend || []).map(x => x.value) },
        { name: '新增笔记', type: 'line', smooth: true, data: (d.noteTrend || []).map(x => x.value) },
        { name: '新增帖子', type: 'line', smooth: true, data: (d.postTrend || []).map(x => x.value) }
      ]
    })
  }
  if (schoolRef.value) {
    const list = d.schoolDistribution || []
    echarts.init(schoolRef.value).setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 120, right: 20, bottom: 20, top: 10 },
      xAxis: { type: 'value' },
      yAxis: { type: 'category', data: list.map(x => x.label).reverse() },
      series: [{ type: 'bar', data: list.map(x => x.value).reverse(), itemStyle: { color: '#e0486c' } }]
    })
  }
  if (auditRef.value) {
    const list = d.auditDistribution || []
    echarts.init(auditRef.value).setOption({
      tooltip: { trigger: 'item' },
      series: [{ type: 'pie', radius: ['40%', '70%'], data: list.map(x => ({ name: x.label, value: x.value })) }]
    })
  }
}

async function load() {
  loading.value = true
  try {
    const resp = await api.overview()
    data.value = resp.data || resp
    await nextTick()
    renderCharts()
  } finally { loading.value = false }
}
onMounted(load)
</script>
