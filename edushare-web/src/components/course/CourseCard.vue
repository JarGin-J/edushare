<template>
  <article class="xhs-card" @click="$emit('open', course)">
    <div class="xhs-cover" style="height:150px">
      <ContentImage v-if="course.coverUrl && !failed" :src="course.coverUrl" :seed="course.courseName" @fail="failed=true" />
      <CourseCover v-else :name="course.courseName || course.courseCode || ('课程 ' + course.id)" />
      <span v-if="course.joined" class="xhs-tag" style="position:absolute;top:8px;left:8px;background:#fff">我的课程</span>
    </div>
    <div class="xhs-body">
      <div class="xhs-title">{{ course.courseName || course.courseCode || ('课程 ' + course.id) }}</div>
      <div class="muted" style="font-size:12px;margin-top:5px">{{ course.teacherName || '任课教师' }} · {{ course.semester || '' }}</div>
      <div class="xhs-author">
        <span class="xhs-tag" v-if="course.classCode">{{ course.classCode }}</span>
        <span class="xhs-tag" v-if="course.source">{{ course.source }}</span>
      </div>
    </div>
  </article>
</template>

<script setup>
import { ref } from 'vue'
import ContentImage from '../ContentImage.vue'
import CourseCover from '../CourseCover.vue'
defineProps({ course: { type: Object, required: true } })
defineEmits(['open'])
const failed = ref(false)
</script>
