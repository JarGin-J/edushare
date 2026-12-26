<template>
  <div class="page">
    <div class="page-header">
      <div class="page-title">课程</div>
      <el-switch v-model="onlySchool" active-text="仅本校" @change="load" />
    </div>
    <div class="filter-bar">
      <el-input v-model="keyword" placeholder="筛选当前页课程名称 / 教师" clearable style="flex:1;min-width:180px" :prefix-icon="SearchIcon" @keyup.enter="page=1;load()" />
      <el-button type="primary" @click="page=1;load()">筛选</el-button>
    </div>
    <div v-if="keyword" class="muted search-hint">当前关键词仅筛选本页已加载的课程；课程接口暂不支持服务端关键词搜索。</div>
    <LoadingState :loading="loading">
      <div class="course-grid">
        <CourseCard v-for="c in filtered" :key="c.id" :course="c" @open="open" />
      </div>
      <EmptyState v-if="!filtered.length" description="暂无课程" />
    </LoadingState>
    <div class="pagination">
      <el-pagination background layout="prev, pager, next" :page-size="size" :total="total" v-model:current-page="page" @current-change="load" />
    </div>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { Search as SearchIcon } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import CourseCard from '../components/course/CourseCard.vue'
import EmptyState from '../components/common/EmptyState.vue'
import LoadingState from '../components/common/LoadingState.vue'

const router = useRouter()
const loading = ref(true)
const list = ref([])
const keyword = ref('')
const onlySchool = ref(false)
const page = ref(1)
const size = ref(20)
const total = ref(0)
const filtered = computed(() => list.value.filter(c => {
  const q = keyword.value.toLowerCase()
  return !q || (String(c.courseName || '').toLowerCase().includes(q) || String(c.teacherName || '').toLowerCase().includes(q))
}))
async function load () {
  loading.value = true
  try {
    const resp = await api.courses({ page: page.value, size: size.value, onlySchool: onlySchool.value })
    const data = resp.data || resp
    list.value = data.records || data.list || []
    total.value = data.total || 0
  } finally { loading.value = false }
}
function open (c) { router.push('/courses/' + c.id) }
onMounted(load)
</script>
