<template>
  <div class="cc-root" :style="rootStyle">
    <span class="cc-watermark cc-wm-a" :class="{ 'cc-left': style.variant === 1 }"></span>
    <span class="cc-watermark cc-wm-b"></span>

    <div v-if="style.variant % 4 === 1" class="cc-layout cc-b">
      <div class="cc-identity"><span class="cc-en">{{ style.english }}</span><i class="cc-line"></i><span class="cc-idx">{{ style.index }}</span></div>
      <div class="cc-bmid">
        <div class="cc-hero">{{ style.hero }}</div>
        <div class="cc-bars"><i></i><i></i><i></i></div>
      </div>
      <div class="cc-bottom">
        <div class="cc-subject">{{ style.label }}</div>
        <div v-if="style.topic && style.topic !== style.hero" class="cc-topic">{{ style.topic }}</div>
      </div>
    </div>

    <div v-else-if="style.variant % 4 === 2" class="cc-layout cc-c">
      <div class="cc-identity"><span class="cc-en">{{ style.english }}</span><span class="cc-idx">{{ style.index }}</span></div>
      <div class="cc-bottom">
        <div class="cc-hero">{{ style.hero }}</div>
        <div v-if="style.topic && style.topic !== style.hero" class="cc-topic">{{ style.topic }}</div>
        <div class="cc-subject">{{ style.label }}</div>
      </div>
    </div>

    <div v-else-if="style.variant % 4 === 3" class="cc-layout cc-d">
      <div class="cc-bg-en">{{ style.english }}</div>
      <div class="cc-hero">{{ style.hero }}</div>
      <div class="cc-bottom">
        <div class="cc-subject">{{ style.label }}</div>
        <div v-if="style.topic && style.topic !== style.hero" class="cc-topic-text">{{ style.topic }}</div>
      </div>
    </div>

    <div v-else class="cc-layout cc-a">
      <div class="cc-identity"><span class="cc-en">{{ style.english }}</span><i class="cc-line"></i><span class="cc-idx">{{ style.index }}</span></div>
      <div class="cc-hero">{{ style.hero }}</div>
      <div class="cc-bottom">
        <div class="cc-subject">{{ style.label }}</div>
        <div v-if="style.topic && style.topic !== style.hero" class="cc-topic">{{ style.topic }}</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { coverStyleOf } from '../utils'

const props = defineProps({
  name: { type: String, default: '' }
})
const style = computed(() => coverStyleOf(props.name))
const rootStyle = computed(() => ({
  background: `linear-gradient(135deg, ${style.value.palette[0]}, ${style.value.palette[1]})`
}))
</script>

<style scoped>
.cc-root { position: relative; width: 100%; height: 100%; min-height: 120px; overflow: hidden; color: #fff; }
.cc-watermark { position: absolute; border-radius: 50%; background: rgba(255,255,255,.08); pointer-events: none; }
.cc-wm-a { width: 120px; height: 120px; top: -28px; right: -24px; }
.cc-wm-a.cc-left { right: auto; left: -24px; }
.cc-wm-b { width: 96px; height: 96px; bottom: -34px; left: -30px; background: rgba(255,255,255,.06); }
.cc-layout { position: relative; z-index: 1; height: 100%; box-sizing: border-box; padding: 14px; display: flex; flex-direction: column; justify-content: space-between; }
.cc-identity { display: flex; align-items: center; gap: 8px; }
.cc-en { font-size: 11px; font-weight: 700; letter-spacing: 1.5px; color: rgba(255,255,255,.9); }
.cc-line { display: block; width: 20px; height: 1px; background: rgba(255,255,255,.5); }
.cc-idx { font-size: 10px; color: rgba(255,255,255,.65); }
.cc-hero { font-size: 27px; font-weight: 700; line-height: 1.25; color: #fff; word-break: break-all; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
.cc-bottom { display: flex; flex-direction: column; gap: 5px; }
.cc-subject { font-size: 11px; font-weight: 600; letter-spacing: 1px; color: rgba(255,255,255,.92); }
.cc-topic { align-self: flex-start; font-size: 11px; color: rgba(255,255,255,.82); background: rgba(255,255,255,.18); border-radius: 999px; padding: 3px 9px; max-width: 100%; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.cc-topic-text { font-size: 11px; color: rgba(255,255,255,.7); max-width: 100%; overflow: hidden; white-space: nowrap; text-overflow: ellipsis; }
.cc-a { align-items: flex-start; }
.cc-a .cc-hero { text-align: center; width: 100%; }
.cc-bmid { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.cc-bmid .cc-hero { font-size: 32px; max-width: 78%; }
.cc-bars { display: flex; flex-direction: column; gap: 8px; flex-shrink: 0; }
.cc-bars i { display: block; height: 6px; border-radius: 999px; width: 28px; background: rgba(255,255,255,.35); }
.cc-bars i:nth-child(2) { width: 18px; background: rgba(255,255,255,.25); }
.cc-bars i:nth-child(3) { width: 24px; background: rgba(255,255,255,.18); }
.cc-c .cc-hero { font-size: 26px; }
.cc-c .cc-bottom { gap: 8px; }
.cc-d { justify-content: center; align-items: stretch; }
.cc-d .cc-bg-en { position: absolute; top: 8px; left: 14px; font-size: 52px; font-weight: 700; letter-spacing: 3px; color: rgba(255,255,255,.16); white-space: nowrap; overflow: hidden; max-width: 100%; }
.cc-d .cc-hero { font-size: 28px; text-align: center; }
.cc-d .cc-bottom { position: absolute; left: 14px; bottom: 14px; }
</style>
