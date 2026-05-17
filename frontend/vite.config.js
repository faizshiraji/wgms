import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    proxy: {
      '/api': { target: 'http://localhost:8080', changeOrigin: true },
      '/wa-bridge': { target: 'http://localhost:3001', changeOrigin: true, rewrite: p => p.replace(/^\/wa-bridge/, '') }
    }
  }
})
