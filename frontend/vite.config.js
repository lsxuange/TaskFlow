import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const proxy = { '/api': { target: 'http://localhost:18080', changeOrigin: true } }

export default defineConfig({
  plugins: [vue()],
  server: { port: 5173, proxy },
  preview: { proxy }
})
