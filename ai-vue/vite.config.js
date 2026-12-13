import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { resolve } from 'path'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src'),
    },
  },
  server: {
    proxy: {
      '/api': {
        // 本地联调指向本机后端（application.yml 里 server.port=1236）
        // 部署/连远程服务器时改回 'http://159.75.169.224:1235'
        target: 'http://localhost:8080',
        //target: 'http://159.75.169.224:1235',
        changeOrigin: true
      }
    }
  }
})
