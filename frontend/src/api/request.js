import axios from 'axios'
import router from '@/router'

// 创建 axios 实例：全站请求都走它
const request = axios.create({
    baseURL: import.meta.env.VITE_API_BASE || '/api',  // 默认 /api，可用环境变量覆盖
    timeout: 10000                           // 超时 10 秒
})

// 登录过期时统一处理：清 token 并跳登录页，记下原路径
function goLogin() {
    localStorage.removeItem('token')
    router.push({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
}

// 请求拦截器：发请求前自动把 token 放进请求头
request.interceptors.request.use(config => {
    const token = localStorage.getItem('token')
    if (token) {
        config.headers.Authorization = `Bearer ${token}`
    }
    return config
})

// 响应拦截器：按后端约定，HTTP 状态码判错误类型，body 里的 code 判具体情况
request.interceptors.response.use(
    response => {
        const res = response.data   // 后端返回 { code, message, data }
        if (response.config.responseType === 'blob') {
            return res
        }
        if (res.code === 0) {
            return res.data           // 成功：直接把 data 交给页面
        }
        if (String(res.code).slice(0, 3) === '401' || res.code === 40301) {
            goLogin()
        }
        return Promise.reject(new Error(res.message || '请求失败'))
    },
    error => {
        const status = error.response?.status
        const message = error.response?.data?.message || error.message || '请求失败'
        if (status === 401) {
            goLogin()
        }
        return Promise.reject(new Error(message))
    }
)

export default request
