import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 用户端网页：对接 C 端用户后台 edushare-server（端口 8080）。
// 开发态通过 /api 代理转发到 8080，配合后端 CORS 全局配置，本地与部署均无跨域问题。
const API_TARGET = process.env.VITE_API_TARGET || 'http://10.8.0.2:8080'

export default defineConfig({
  plugins: [vue()],
  server: {
    host: '0.0.0.0',
    port: 5173,
    proxy: {
      '/api': {
        target: API_TARGET,
        changeOrigin: true
      }
    }
  },
  preview: {
    host: '0.0.0.0',
    port: 5173,
    proxy: {
      '/api': {
        target: API_TARGET,
        changeOrigin: true
      }
    }
  }
})
