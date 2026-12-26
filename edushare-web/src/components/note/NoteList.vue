<template>
  <div class="xhs-grid">
    <template v-for="entry in feed" :key="entry.key">
      <article v-if="entry.kind === 'ad'" class="xhs-card" @click="$emit('openAd', entry.item)">
        <div class="xhs-cover" style="height:120px">
          <ContentImage v-if="entry.item.coverUrl" :src="entry.item.coverUrl" :seed="entry.item.title || entry.item.displayText" />
          <div v-else class="xhs-cover-fallback" :style="{background: grad(entry.item.title || entry.item.displayText)}"><el-icon><Picture /></el-icon></div>
          <span class="ad-corner">广告</span>
        </div>
        <div class="xhs-body">
          <div class="xhs-title">{{ entry.item.displayText || entry.item.title || '广告' }}</div>
          <div class="xhs-author">
            <AvatarImage :src="entry.item.merchantAvatarUrl" :seed="entry.item.merchantName" :size="22" />
            <span class="nm">{{ entry.item.merchantName || '广告' }}</span>
          </div>
        </div>
      </article>
      <NoteCard v-else :note="entry.item" @open="$emit('open', $event)" @like="$emit('like', $event)" />
    </template>
  </div>
  <EmptyState v-if="!notes.length" description="暂无笔记" />
</template>

<script setup>
import { computed } from 'vue'
import { Picture } from '@element-plus/icons-vue'
import NoteCard from './NoteCard.vue'
import ContentImage from '../ContentImage.vue'
import AvatarImage from '../AvatarImage.vue'
import EmptyState from '../common/EmptyState.vue'
import { mergeAds, grad } from '../../utils'
const props = defineProps({
  notes: { type: Array, default: () => [] },
  ads: { type: Array, default: () => [] },
  scope: { type: String, default: 'ALL' },
  slotPrefix: { type: String, default: 'notes' }
})
defineEmits(['open', 'like', 'openAd'])
const feed = computed(() => mergeAds(props.notes, props.ads, props.slotPrefix, props.scope))
</script>

<style scoped>
.ad-corner { position: absolute; right: 8px; bottom: 8px; background: rgba(0,0,0,.58); color:#fff; font-size: 11px; padding: 2px 6px; border-radius: 4px; }
.xhs-cover { position: relative; }
</style>
