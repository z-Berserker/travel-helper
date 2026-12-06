import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

/**
 * 局域网访问时浏览器会给 /api 请求带上 Origin(如 http://10.x.x.x:5173)，
 * 后端 CORS 只放行本机，会被拒 403。开发代理里移除 Origin，交后端按同源处理。
 */
const stripOrigin = (proxy: any) => {
  proxy.on('proxyReq', (proxyReq: any) => {
    proxyReq.removeHeader('origin')
  })
}

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    // 监听 0.0.0.0，同一局域网的其它电脑可通过「http://本机局域网IP:5173」访问
    host: true,
    port: 5173,
    // 允许通过内网穿透域名(ngrok/cpolar 等)访问，否则 Vite 会以 host 校验拦截
    allowedHosts: true,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        configure: stripOrigin
      },
      '/uploads': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        configure: stripOrigin
      },
      '/ws': {
        target: 'http://localhost:8080',
        ws: true,
        changeOrigin: true
      }
    }
  }
})