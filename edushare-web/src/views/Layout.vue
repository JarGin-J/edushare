<template>
  <div style="min-height:100%">
    <AppHeader :unread="unread" />
    <div class="app-main">
      <router-view v-slot="{ Component }">
        <component :is="Component" :on-unread-change="loadUnread" />
      </router-view>
    </div>
    <MobileNav />
    <AiFloatingButton />
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import AppHeader from '../components/layout/AppHeader.vue'
import MobileNav from '../components/layout/MobileNav.vue'
import AiFloatingButton from '../components/layout/AiFloatingButton.vue'
import { useAuthStore } from '../store/auth'
import { api } from '../api'

const auth = useAuthStore()
const unread = ref(0)
async function loadUnread () {
  if (!auth.isLogin) return
  try { const resp = await api.unreadCount(); unread.value = resp.data || 0 } catch (e) { /* 静默 */ }
}
let timer = null
onMounted(() => { loadUnread(); timer = setInterval(loadUnread, 15000) })
onUnmounted(() => { if (timer) clearInterval(timer) })
</script>
