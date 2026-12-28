import {
    defineConfig
} from 'vite'
import vue from '@vitejs/plugin-vue'
import {
    fileURLToPath, URL
} from 'node:url'

export default defineConfig({
    // 让 Vite 能识别 .vue 单文件组件
    plugins: [vue()],

    // 路径别名：代码里写 @/api/goods.js，等价于 src/api/goods.js
    resolve: {
        alias: {
            '@': fileURLToPath(new URL('./src', import.meta.url))
        }
    },

    // 开发服务器配置
    server: {
        port: 5173,                 // 前端访问 http://localhost:5173
        proxy: {
            '/api': {                 // 凡是 /api 开头的请求
                target: 'http://127.0.0.1:8080',  // 转发给后端
                changeOrigin: true      // 让后端以为是同源请求，绕开跨域
            }
        }
    }
})
