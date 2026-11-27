import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 前端仅通过相对路径访问后端接口，开发期由 vite 代理到本机 8080
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  build: {
    // 内网单机系统，Element Plus 全量引入换取配置简单；按库拆包避免单文件过大
    chunkSizeWarningLimit: 1000,
    rollupOptions: {
      output: {
        manualChunks: {
          vue: ['vue', 'vue-router'],
          'element-plus': ['element-plus'],
          'vxe-table': ['vxe-table']
        }
      }
    }
  },
  server: {
    port: 5173,
    proxy: {
      '/auth': 'http://127.0.0.1:8080',
      '/sys': 'http://127.0.0.1:8080',
      '/md': 'http://127.0.0.1:8080',
      '/fm': 'http://127.0.0.1:8080',
      '/sod': 'http://127.0.0.1:8080',
      '/actuator': 'http://127.0.0.1:8080'
    }
  }
})
