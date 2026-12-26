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
    proxy: {
      '/api': { target: 'http://localhost:8080', changeOrigin: true },
      '/git': { target: 'http://localhost:8080', changeOrigin: true }
    }
  }
})