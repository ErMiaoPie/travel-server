import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 开发 / 预览时把 /api 代理到本地 Spring Boot 服务，避免跨域问题
const proxy = {
  '/api': {
    target: 'http://127.0.0.1:8080',
    changeOrigin: true,
  },
}

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    host: true,
    proxy,
  },
  preview: {
    port: 4173,
    proxy,
  },
})
