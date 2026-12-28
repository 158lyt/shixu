import request from './request'
import {
    USE_MOCK,
    mockLogin,
    mockRegister,
    mockGetProfile,
    logout as mockLogout,
    updateProfile as mockUpdateProfile,
    submitVerify as mockSubmitVerify,
    uploadImage as mockUploadImage
} from './mock'

// 用户与认证接口。USE_MOCK=true 时走 mock.js 假数据，接口路径与后端《接口清单 v1》一致
export function login(data) {
    if (USE_MOCK) return mockLogin(data)
    const payload = { account: data.account || data.phone || data.email, password: data.password }
    return request.post('/user/login', payload)
}

export function register(data) {
    return USE_MOCK ? mockRegister() : request.post('/user/register', data)
}

export function getProfile() {
    return USE_MOCK ? mockGetProfile() : request.get('/user/me')
}

export function updateProfile(data) {
    return USE_MOCK ? mockUpdateProfile(data) : request.put('/user/me', data)
}

export function submitVerify(data) {
    return USE_MOCK ? mockSubmitVerify(data) : request.put('/user/real-name', data)
}

export function logout() {
    return USE_MOCK ? mockLogout() : request.post('/user/logout')
}

// 图片上传：真接口 POST /upload（multipart/form-data），返回 { url }
export function uploadImage(file) {
    if (USE_MOCK) return mockUploadImage(file)
    const form = new FormData()
    form.append('file', file)
    return request.post('/upload', form, { headers: { 'Content-Type': 'multipart/form-data' } })
}
