<template>
  <article class="xhs-card" @click="$emit('open', note)">
    <div class="xhs-cover" style="height:120px">
      <ContentImage v-if="firstImage(note.content)" :src="firstImage(note.content)" :seed="note.title || note.content" />
      <div v-else class="xhs-cover-fallback" :style="{background: grad(note.title || note.content)}"><el-icon><Document /></el-icon></div>
      <span v-if="note.auditStatus === 'APPROVED'" class="xhs-tag" style="position:absolute;top:8px;left:8px;background:#fff;color:var(--success)">已通过</span>
    </div>
    <div class="xhs-body">
      <div class="xhs-title">{{ note.title || excerpt(note.content, 24) }}</div>
      <div v-if="note.courseName" class="note-course-label"><el-icon><Collection /></el-icon>{{ note.courseName }}</div>
      <div class="muted" style="font-size:12px;margin-top:6px;line-height:1.5">{{ excerpt(note.content, 60) }}</div>
      <div class="xhs-author">
        <AvatarImage :src="note.authorAvatar" :seed="note.authorNickname" :size="22" />
        <span class="nm">{{ note.authorNickname || '同学' }}</span>
        <span class="xhs-like" :class="{on: note.liked}" @click.stop="$emit('like', note)"><el-icon><Star /></el-icon>{{ note.likeCount || 0 }}</span>
      </div>
    </div>
  </article>
</template>

<script setup>
import ContentImage from '../ContentImage.vue'
import AvatarImage from '../AvatarImage.vue'
import { firstImage, excerpt, grad, initial } from '../../utils'
defineProps({ note: { type: Object, required: true } })
defineEmits(['open', 'like'])
</script>
