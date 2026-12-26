<template>
  <div class="detail-hero">
    <ContentImage v-if="course.coverUrl && !failed" :src="course.coverUrl" :seed="course.courseName" @fail="failed=true" />
    <CourseCover v-else :name="course.courseName || course.courseCode || ('课程 ' + course.id)" />
  </div>
  <div class="section-title">
    <div>
      <div style="font-size:20px;font-weight:700">{{ course.courseName || course.courseCode }}</div>
      <div class="muted" style="margin-top:5px">{{ course.teacherName || '任课教师' }} · {{ course.semester || '' }} · {{ members }} 位同学</div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import ContentImage from '../ContentImage.vue'
import CourseCover from '../CourseCover.vue'
defineProps({ course: { type: Object, required: true }, members: { type: Number, default: 0 } })
const failed = ref(false)
</script>
