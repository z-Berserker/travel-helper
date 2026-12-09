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
  // 构建时间戳注入前端，页头可见——用于肉眼分辨浏览器缓存的新旧版本
  define: {
    __BUILD_TIME__: JSON.stringify(new Date().toISOString().replace('T', ' ').slice(0, 19) + ' UTC')
  },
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
  },
  build: {
    rollupOptions: {
      output: {
        // 大体积依赖拆为独立 chunk：版本稳定、内容不变时可长期命中浏览器缓存，
        // 业务代码改动只需重新下载小的业务 chunk
        manualChunks(id) {
          if (id.includes('node_modules')) {
            if (id.includes('echarts') || id.includes('zrender')) return 'echarts'
            if (id.includes('element-plus') || id.includes('@element-plus')) return 'element-plus'
            return 'vendor'
          }
        }
      }
    }
  }
})