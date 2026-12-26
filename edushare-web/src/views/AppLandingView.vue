<template>
  <div class="landing">
    <header class="nav">
      <div class="nav-inner">
        <div class="brand">
          <img src="/logo.svg" alt="" />
          <span>{{ appName }}</span>
        </div>
        <nav class="links">
          <a @click.prevent="scrollTo('intro')">应用介绍</a>
          <a v-if="screenshots.length" @click.prevent="scrollTo('shots')">应用截图</a>
          <a v-if="latest.versionName" @click.prevent="scrollTo('changelog')">更新日志</a>
          <a v-if="developerTeam" @click.prevent="scrollTo('team')">开发团队</a>
        </nav>
        <el-button type="primary" round @click="enterWeb">进入网页版</el-button>
      </div>
    </header>

    <div v-if="loading" class="state-box">正在加载 {{ appName }} …</div>
    <div v-else-if="error" class="state-box">
      <p>{{ error }}</p>
      <el-button type="primary" round @click="load">重新加载</el-button>
    </div>

    <template v-else>
      <section class="hero">
        <div class="hero-inner">
          <div class="hero-text">
            <div class="badge" v-if="latest.versionName">
              最新版本 v{{ latest.versionName }}<span v-if="latest.publishedAt"> · {{ latest.publishedAt.slice(0, 10) }} 发布</span>
            </div>
            <h1>{{ appName }}</h1>
            <p class="tagline">{{ tagline }}</p>
            <p class="brief">{{ intro }}</p>
            <div class="hero-actions">
              <el-button type="primary" size="large" round :disabled="!latest.downloadUrl" @click="downloadApp">
                下载 Android App
              </el-button>
              <el-button size="large" round @click="enterWeb">进入网页版</el-button>
            </div>
            <p class="meta" v-if="latest.fileSize || latest.versionName">
              <template v-if="latest.versionName">v{{ latest.versionName }}</template>
              <template v-if="latest.fileSize"> · 安装包 {{ formatSize(latest.fileSize) }}</template>
              <template v-if="!latest.downloadUrl"> · 下载地址暂未发布</template>
            </p>
          </div>
          <div class="hero-visual">
            <div class="phone-frame">
              <img v-if="coverShot" :src="coverShot.url" :alt="coverShot.tagline || appName" />
              <img v-else src="/logo.svg" alt="" class="logo-big" />
            </div>
            <div class="phone-caption">{{ coverShot && coverShot.tagline ? coverShot.tagline : tagline }}</div>
          </div>
        </div>
      </section>

      <section id="intro" class="section" v-if="intro">
        <div class="section-inner">
          <h2>关于 {{ appName }}</h2>
          <p class="intro-text">{{ intro }}</p>
          <div class="cta-row">
            <el-button type="primary" size="large" round :disabled="!latest.downloadUrl" @click="downloadApp">立即下载</el-button>
            <el-button size="large" round @click="enterWeb">在浏览器中使用</el-button>
          </div>
        </div>
      </section>

      <section id="shots" class="section section-alt" v-if="screenshots.length">
        <div class="section-inner">
          <h2>应用截图</h2>
          <div class="shots">
            <div class="shot-card" v-for="(shot, idx) in screenshots" :key="idx">
              <img :src="shot.url" :alt="shot.tagline || (appName + ' 截图')" loading="lazy" />
              <p class="shot-tagline" v-if="shot.tagline">{{ shot.tagline }}</p>
            </div>
          </div>
        </div>
      </section>

      <section id="changelog" class="section" v-if="latest.versionName || history.length">
        <div class="section-inner">
          <h2>版本更新</h2>
          <div class="latest-card" v-if="latest.versionName">
            <div class="latest-head">
              <span class="version">v{{ latest.versionName }}</span>
              <span class="time" v-if="latest.publishedAt">{{ latest.publishedAt }}</span>
              <el-tag v-if="latest.forceUpdate" type="danger" size="small">重要更新</el-tag>
            </div>
            <p class="notes" v-if="latest.releaseNotes">{{ latest.releaseNotes }}</p>
            <el-button type="primary" round :disabled="!latest.downloadUrl" @click="downloadApp">下载此版本</el-button>
          </div>
          <div class="history" v-if="history.length > 1">
            <h3>历史更新日志</h3>
            <div class="history-item" v-for="item in history.slice(1)" :key="item.id || item.versionCode">
              <div class="history-head">
                <span class="version">v{{ item.versionName }}</span>
                <span class="time" v-if="item.publishedAt">{{ item.publishedAt }}</span>
              </div>
              <p class="notes" v-if="item.releaseNotes">{{ item.releaseNotes }}</p>
            </div>
          </div>
        </div>
      </section>

      <section id="team" class="section section-alt" v-if="developerTeam">
        <div class="section-inner">
          <h2>开发团队</h2>
          <p class="intro-text">{{ developerTeam }}</p>
        </div>
      </section>

      <footer class="footer">
        <img src="/logo.svg" alt="" class="footer-logo" />
        <p class="footer-name">{{ appName }}</p>
        <div class="cta-row">
          <el-button type="primary" round :disabled="!latest.downloadUrl" @click="downloadApp">下载 Android App</el-button>
          <el-button round @click="enterWeb">进入网页版</el-button>
        </div>
        <p class="copyright">{{ appName }} · 用心做校园学习社区</p>
      </footer>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { fetchAppLanding } from '../api'

const router = useRouter()
const loading = ref(true)
const error = ref('')
const data = ref({})
const appName = computed(() => data.value.appName || '智学汇')
const tagline = computed(() => data.value.tagline || '校园知识共同体 · 让每份知识都被沉淀')
const intro = computed(() => data.value.intro || '')
const developerTeam = computed(() => data.value.developerTeam || '')
const webUrl = computed(() => data.value.webUrl || '')
const screenshots = computed(() => (Array.isArray(data.value.screenshots) ? data.value.screenshots.filter(s => s && s.url) : []))
const coverShot = computed(() => screenshots.value[0] || null)
const latest = computed(() => data.value.latest || {})
const history = computed(() => (Array.isArray(data.value.history) ? data.value.history : []))

function scrollTo (id) {
  const el = document.getElementById(id)
  if (el) el.scrollIntoView({ behavior: 'smooth', block: 'start' })
}
function formatSize (bytes) {
  if (!bytes) return ''
  if (bytes >= 1024 * 1024) return (bytes / 1024 / 1024).toFixed(2) + ' MB'
  if (bytes >= 1024) return (bytes / 1024).toFixed(1) + ' KB'
  return bytes + ' B'
}
function downloadApp () {
  const url = latest.value.downloadUrl
  if (!url) return
  window.open(url, '_blank')
}
function enterWeb () {
  if (webUrl.value && /^https?:\/\//i.test(webUrl.value)) {
    window.location.href = webUrl.value
  } else {
    router.push('/home')
  }
}
async function load () {
  loading.value = true
  error.value = ''
  try {
    data.value = (await fetchAppLanding()) || {}
  } catch (e) {
    error.value = e.message || '宣传页加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}
onMounted(load)
</script>

<style scoped>
.landing { min-height: 100vh; background: #fff; color: #1f2329; }
.nav { position: sticky; top: 0; z-index: 10; background: rgba(255, 255, 255, .92); backdrop-filter: blur(10px); border-bottom: 1px solid #f0f1f3; }
.nav-inner { max-width: 1120px; margin: 0 auto; height: 64px; padding: 0 20px; display: flex; align-items: center; gap: 24px; }
.brand { display: flex; align-items: center; gap: 10px; font-size: 18px; font-weight: 700; color: #e0486c; }
.brand img { width: 30px; height: 30px; border-radius: 8px; }
.links { flex: 1; display: flex; gap: 22px; }
.links a { color: #5b626e; text-decoration: none; font-size: 14px; }
.links a:hover { color: #e0486c; }
.state-box { max-width: 720px; margin: 120px auto; text-align: center; color: #6b7280; font-size: 15px; }
.hero { background: linear-gradient(135deg, #fff5f7 0%, #f6f8ff 55%, #fff 100%); padding: 72px 20px 80px; }
.hero-inner { max-width: 1120px; margin: 0 auto; display: flex; align-items: center; gap: 56px; }
.hero-text { flex: 1; min-width: 0; }
.badge { display: inline-block; padding: 6px 14px; border-radius: 999px; background: #ffe8ee; color: #d1325a; font-size: 13px; margin-bottom: 18px; }
.hero h1 { font-size: 52px; line-height: 1.15; margin: 0 0 16px; letter-spacing: 1px; }
.tagline { font-size: 20px; color: #e0486c; font-weight: 600; margin: 0 0 16px; }
.brief { font-size: 15px; line-height: 1.9; color: #4b5260; margin: 0 0 28px; white-space: pre-wrap; display: -webkit-box; -webkit-line-clamp: 4; -webkit-box-orient: vertical; overflow: hidden; }
.hero-actions, .cta-row { display: flex; gap: 12px; flex-wrap: wrap; }
.hero-actions .el-button, .cta-row .el-button { min-width: 150px; }
.meta { margin-top: 14px; font-size: 13px; color: #8a909c; }
.hero-visual { width: 300px; flex-shrink: 0; display: flex; flex-direction: column; align-items: center; }
.phone-frame { width: 250px; height: 520px; border-radius: 34px; border: 8px solid #1f2329; background: #f6f7fb; overflow: hidden; box-shadow: 0 24px 60px rgba(31, 35, 41, .18); display: flex; align-items: center; justify-content: center; }
.phone-frame img { width: 100%; height: 100%; object-fit: cover; }
.logo-big { width: 96px !important; height: 96px !important; object-fit: contain !important; border-radius: 22px; }
.phone-caption { margin-top: 16px; font-size: 13px; color: #5b626e; text-align: center; max-width: 260px; }
.section { padding: 68px 20px; }
.section-alt { background: #f7f8fb; }
.section-inner { max-width: 1120px; margin: 0 auto; }
.section h2 { font-size: 30px; margin: 0 0 22px; }
.section h3 { font-size: 18px; margin: 34px 0 14px; color: #3b4250; }
.intro-text { font-size: 16px; line-height: 2; color: #4b5260; white-space: pre-wrap; margin: 0 0 26px; }
.shots { display: flex; gap: 22px; overflow-x: auto; padding: 8px 4px 18px; scroll-snap-type: x mandatory; }
.shot-card { flex: 0 0 240px; scroll-snap-align: start; }
.shot-card img { width: 240px; height: 480px; object-fit: cover; border-radius: 22px; border: 5px solid #fff; box-shadow: 0 12px 30px rgba(31, 35, 41, .12); background: #eef0f5; }
.shot-tagline { margin: 12px 4px 0; font-size: 14px; line-height: 1.6; color: #4b5260; text-align: center; }
.latest-card { background: #fff; border: 1px solid #f0e3e8; border-radius: 18px; padding: 24px; box-shadow: 0 10px 30px rgba(224, 72, 108, .08); }
.latest-head, .history-head { display: flex; align-items: center; gap: 12px; margin-bottom: 10px; }
.version { font-size: 20px; font-weight: 700; color: #e0486c; }
.time { font-size: 13px; color: #8a909c; }
.notes { white-space: pre-wrap; line-height: 1.9; color: #4b5260; margin: 0 0 16px; font-size: 15px; }
.history-item { background: #fff; border-radius: 14px; padding: 18px 20px; margin-bottom: 12px; border: 1px solid #eef0f4; }
.history-item .version { font-size: 16px; }
.footer { text-align: center; padding: 56px 20px 48px; background: linear-gradient(180deg, #fff, #fff5f7); }
.footer-logo { width: 56px; height: 56px; border-radius: 14px; }
.footer-name { font-size: 20px; font-weight: 700; margin: 10px 0 18px; color: #e0486c; }
.footer .cta-row { justify-content: center; }
.copyright { margin-top: 26px; font-size: 12px; color: #9aa0ab; }
@media (max-width: 860px) {
  .links { display: none; }
  .hero-inner { flex-direction: column; text-align: center; gap: 36px; }
  .hero h1 { font-size: 38px; }
  .hero-actions, .cta-row { justify-content: center; }
  .hero-visual { width: 100%; }
}
</style>
