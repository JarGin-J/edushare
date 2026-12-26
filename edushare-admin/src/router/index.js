import { createRouter, createWebHashHistory } from 'vue-router'
import { useAuthStore } from '../store/auth'

const routes = [
  { path: '/login', component: () => import('../views/LoginView.vue'), meta: { public: true } },
  {
    path: '/',
    component: () => import('../views/Layout.vue'),
    children: [
      { path: '', redirect: '/dashboard' },
      { path: 'dashboard', component: () => import('../views/DashboardView.vue'), meta: { title: '统计概览' } },
      { path: 'users', component: () => import('../views/UsersView.vue'), meta: { title: '用户管理' } },
      { path: 'notes', component: () => import('../views/NotesView.vue'), meta: { title: '笔记管理' } },
      { path: 'campus', component: () => import('../views/CampusView.vue'), meta: { title: '校园贴子管理' } },
      { path: 'review', component: () => import('../views/ReviewView.vue'), meta: { title: '内容审核' } },
      { path: 'logs', component: () => import('../views/LogsView.vue'), meta: { title: '操作日志' } },
      { path: 'ai-keys', component: () => import('../views/AiKeysView.vue'), meta: { title: 'AI API Key 管理' } },
      { path: 'admins', component: () => import('../views/AdminsView.vue'), meta: { title: '管理员账号' } },
      { path: 'messages', component: () => import('../views/MessagesView.vue'), meta: { title: '系统消息推送' } },
      { path: 'splash', component: () => import('../views/SplashSettingsView.vue'), meta: { title: 'App 开屏图设置' } },
      { path: 'ads', component: () => import('../views/AdsSettingsView.vue'), meta: { title: '广告投放管理' } },
      { path: 'app-release', component: () => import('../views/AppReleaseView.vue'), meta: { title: 'App 宣传与版本发布' } }
    ]
  }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const auth = useAuthStore()
  if (to.meta.public) return next()
  if (!auth.token || !auth.isAdmin) return next('/login')
  next()
})

export default router
