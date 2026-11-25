import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 通道 1 专用端口：前端 5170，后端 8080（见 pipeline/RUN_PROMPT.md 通道表）
// 本机 8080 被其它进程占用时，可用 API_TARGET 环境变量临时指向别处，默认仍是 8080
const API_TARGET = process.env.API_TARGET || 'http://127.0.0.1:8080'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5170,
    strictPort: true,
    host: '127.0.0.1',
    proxy: {
      '/api': { target: API_TARGET, changeOrigin: true },
      '/uploads': { target: API_TARGET, changeOrigin: true }
    }
  },
  preview: { port: 5170, strictPort: true },
  build: {
    outDir: 'dist',
    chunkSizeWarningLimit: 1600
  }
})
