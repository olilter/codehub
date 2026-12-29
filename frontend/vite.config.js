import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import Icons from 'unplugin-icons/vite'

export default defineConfig({
  plugins: [
    vue(),
    // Lucide 图标按需编译为 Vue 组件，构建期产物、完全离线
    // 描边 1.75（默认 2）：小尺寸下更精致，贴近 Linear 系光学观感
    Icons({
      compiler: 'vue3',
      scale: 1,
      iconCustomizer(collection, icon, props) {
        props['stroke-width'] = 1.75
      }
    })
  ],
  server: {
    port: 5173,
    // 开发态页面安全头；生产由反向代理统一添加（含 HSTS）
    headers: {
      'X-Content-Type-Options': 'nosniff',
      'X-Frame-Options': 'DENY',
      'Referrer-Policy': 'strict-origin-when-cross-origin',
      'Content-Security-Policy': "default-src 'self'; script-src 'self' 'unsafe-eval'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; connect-src 'self' ws://localhost:5173; frame-ancestors 'none'; base-uri 'self'"
    },
    proxy: {
      '/api': { target: 'http://localhost:8080', changeOrigin: true },
      '/git': { target: 'http://localhost:8080', changeOrigin: true }
    }
  }
})