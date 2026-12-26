// 全局单端在线挤下线监听：SSE KICK_OUT 或 HTTP 1003 时弹出只能点确定的模态框，确定后退出登录。
import { useAuthStore } from './store/auth'

let kicked = false
let source = null

function forceLogout () {
  // 被挤下线时绝不能再调服务端 /auth/logout：后端按当前 userId 作废旧会话，
  // 会把刚在另一设备登录的新会话一起踢掉，且旧 token 的 1003 响应会再次触发弹窗死循环。
  const auth = useAuthStore()
  auth.token = ''
  auth.refreshToken = ''
  auth.user = null
  localStorage.removeItem('edushare_web_token')
  localStorage.removeItem('edushare_web_refresh_token')
  localStorage.removeItem('edushare_web_user')
  if (window.location.hash !== '#/login') window.location.hash = '#/login'
}

function showKickDialog (text) {
  if (kicked) return
  kicked = true
  const old = document.getElementById('edushare-kick-dialog')
  if (old) old.remove()
  const mask = document.createElement('div')
  mask.id = 'edushare-kick-dialog'
  mask.style.cssText = 'position:fixed;inset:0;z-index:99999;background:rgba(0,0,0,.55);display:flex;align-items:center;justify-content:center;'
  const box = document.createElement('div')
  box.style.cssText = 'width:min(420px,90vw);background:#fff;border-radius:16px;padding:24px;box-shadow:0 18px 48px rgba(0,0,0,.25);font-family:inherit;'
  const title = document.createElement('div')
  title.textContent = String(text || '').includes('账号已在其他设备登录') ? '账号已在其他设备登录' : '登录状态已失效'
  title.style.cssText = 'font-size:18px;font-weight:700;color:#e0486c;margin-bottom:12px;'
  const body = document.createElement('div')
  body.textContent = text || '你的账号已被挤下线，当前设备已退出登录。'
  body.style.cssText = 'font-size:14px;line-height:1.7;color:#333;white-space:pre-wrap;word-break:break-all;'
  const btn = document.createElement('button')
  btn.textContent = '确定'
  btn.style.cssText = 'margin-top:20px;width:100%;height:40px;border:0;border-radius:8px;background:#e0486c;color:#fff;font-size:15px;font-weight:600;cursor:pointer;'
  btn.onclick = () => { mask.remove(); kicked = false; if (source) { try { source.close() } catch (_) {}; source = null }; forceLogout() }
  box.append(title, body, btn)
  mask.appendChild(box)
  document.body.appendChild(mask)
}

export function installKickoutGuard (app) {
  window.addEventListener('edushare:kickout', e => {
    showKickDialog(e.detail)
    try { source && source.close() } catch (_) {}
  })
  window.addEventListener('edushare:session-restored', () => {
    if (kicked) return
    try { source && source.close() } catch (_) {}
    source = null
    setTimeout(startSse, 200)
  })
  const startSse = () => {
    if (!localStorage.getItem('edushare_web_token') || kicked) return
    if (source) return
    try {
      const base = (import.meta.env.VITE_API_BASE_URL || 'https://api.example.com/api/v1').replace(/\/$/, '')
      const jwt = localStorage.getItem('edushare_web_token') || ''
      const tokenAtConnect = jwt
      source = new EventSource(base + '/notifications/stream?token=' + encodeURIComponent(jwt), {
        withCredentials: true
      })
      // 后端 SseEmitter 使用 event: notification 命名事件，EventSource.onmessage 只接收默认 message 事件，
      // 必须显式监听 notification，否则 Web 永远收不到 KICK_OUT 推送（表现为 Web 一直在线）。
      const onNotification = e => {
        try {
          const d = JSON.parse(e.data)
          if (d && d.type === 'KICK_OUT') {
            const detail = d.commentContent || ('账号：' + (d.accountName || '') + '\n时间：' + (d.loginTime || '') + '\n登录 IP：' + (d.loginIp || '') + '\n原因：' + (d.kickReason || ''))
            sessionStorage.setItem('edushare_kick_notice', detail)
            window.dispatchEvent(new CustomEvent('edushare:kickout', { detail }))
          }
        } catch (_) {}
      }
      source.addEventListener('notification', onNotification)
      source.onmessage = onNotification
      source.onerror = () => {
        try { source.close() } catch (_) {}
        source = null
        // SSE 断开时立即用 /users/me 探活，若后端已判定掉线则弹窗回登录页
        if (!kicked && localStorage.getItem('edushare_web_token')) {
          fetch(base + '/users/me', { headers: { Authorization: 'Bearer ' + localStorage.getItem('edushare_web_token') } })
            .then(r => r.json().then(d => ({ status: r.status, data: d })).catch(() => ({ status: r.status, data: {} })))
            .then(({ status, data }) => {
              const msg = String(data.message || '')
              // 仅会话过期/已作废才提示；access token 过期交由正常请求静默刷新，不误弹窗
              if (status === 401 && (msg.includes('登录状态已过期') || msg.includes('账号已在其他设备登录'))
                  && localStorage.getItem('edushare_web_token') === tokenAtConnect) {
                window.dispatchEvent(new CustomEvent('edushare:kickout', { detail: msg || '登录状态已失效，请重新登录' }))
              }
            }).catch(() => {})
        }
        setTimeout(startSse, 5000)
      }
    } catch (_) {}
  }
  setTimeout(startSse, 1000)
  app.config.globalProperties.$startKickSse = startSse
}
