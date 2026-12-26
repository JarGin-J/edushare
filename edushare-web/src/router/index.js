import { createRouter, createWebHashHistory } from 'vue-router'
import { useAuthStore } from '../store/auth'

const routes = [
  { path: '/login', component: () => import('../views/LoginView.vue'), meta: { public: true, title: '登录' } },
  { path: '/register', component: () => import('../views/RegisterView.vue'), meta: { public: true, title: '注册' } },
  { path: '/share/:type/:id', component: () => import('../views/ShareView.vue'), meta: { public: true, title: '分享' } },
  { path: '/agreement/:type', component: () => import('../views/AgreementView.vue'), meta: { public: true, title: '协议' } },
  { path: '/ad/:id', component: () => import('../views/AdView.vue'), meta: { public: true, title: '广告' } },
  { path: '/app', component: () => import('../views/AppLandingView.vue'), meta: { public: true, title: '下载智学汇 App' } },
  {
    path: '/',
    component: () => import('../views/Layout.vue'),
    children: [
      { path: '', redirect: '/home' },
      { path: 'home', component: () => import('../views/HomeView.vue'), meta: { title: '首页' } },
      { path: 'courses', component: () => import('../views/CoursesView.vue'), meta: { title: '课程' } },
      { path: 'courses/:id', component: () => import('../views/CourseDetailView.vue'), meta: { title: '课程知识空间' } },
      { path: 'notes', component: () => import('../views/NotesView.vue'), meta: { title: '笔记' } },
      { path: 'notes/:id', component: () => import('../views/NoteDetailView.vue'), meta: { title: '笔记详情' } },
      { path: 'campus', component: () => import('../views/CampusView.vue'), meta: { title: '校园圈' } },
      { path: 'campus/:id', component: () => import('../views/CampusPostDetailView.vue'), meta: { title: '帖子详情' } },
      { path: 'ai', component: () => import('../views/AiView.vue'), meta: { title: 'AI 助手' } },
      { path: 'notifications', component: () => import('../views/NotificationsView.vue'), meta: { title: '通知' } },
      { path: 'profile', component: () => import('../views/ProfileView.vue'), meta: { title: '我的' } }
    ]
  }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

let verifiedToken = ''
async function ensureSession (auth) {
  const token = localStorage.getItem('edushare_web_token')
  if (!token) return false
  if (verifiedToken === token && auth.isLogin) return true
  const ok = await auth.restoreSession()
  verifiedToken = ok ? (localStorage.getItem('edushare_web_token') || '') : ''
  return ok
}

router.beforeEach(async (to, from, next) => {
  const auth = useAuthStore()
  const token = localStorage.getItem('edushare_web_token')
  // 本地仍有 token 时先静默校验/续期，有效则直接进入，绝不重复调用 /auth/login 触发单端挤下线
  if (to.path === '/login' && token) {
    if (await ensureSession(auth)) {
      const redirect = to.query.redirect
      return next(typeof redirect === 'string' && redirect.startsWith('/') ? redirect : '/home')
    }
  }
  if (to.meta.public) return next()
  if (!(await ensureSession(auth))) {
    return next('/login?redirect=' + encodeURIComponent(to.fullPath))
  }
  next()
})

export default router
