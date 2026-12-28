import request from './request'
import {
    USE_MOCK,
    getMerchantProfile as mockGetMerchantProfile,
    applyMerchant as mockApplyMerchant,
    getMyServices as mockGetMyServices,
    getOnlineServices as mockGetOnlineServices,
    saveService as mockSaveService,
    updateServiceStatus as mockUpdateServiceStatus,
    getMerchantStats as mockGetMerchantStats,
    getServices as mockGetAllServices,
    getMerchantServices as mockGetMerchantServices,
    adminUpdateServiceStatus as mockAdminUpdateServiceStatus,
    getMerchantList as mockGetMerchantList
} from './mock'

function list(res) {
    return Array.isArray(res) ? res : (res?.content ?? [])
}

// 服务商资料 GET /merchant/me
export function getMerchantProfile() {
    return USE_MOCK ? mockGetMerchantProfile() : request.get('/merchant/me')
}

// 入驻申请 POST /merchant/apply
export function applyMerchant(data) {
    return USE_MOCK ? mockApplyMerchant(data) : request.post('/merchant/apply', data)
}

// 我的服务项目 GET /merchant/service?page&size
export function getMyServices(params = {}) {
    return USE_MOCK ? mockGetMyServices(params) : request.get('/merchant/service', { params: { page: 0, size: 100, ...params } }).then(list)
}

// 学生端上架服务 GET /service/online?page&size
export function getOnlineServices(params = {}) {
    return USE_MOCK ? mockGetOnlineServices(params) : request.get('/service/online', { params: { page: 0, size: 100, ...params } }).then(list)
}

// 公开：已入驻服务商列表 GET /merchant/list?campus&page&size
export function getMerchantList(params = {}) {
    return USE_MOCK ? mockGetMerchantList(params) : request.get('/merchant/list', { params: { page: 0, size: 100, ...params } }).then(list)
}

// 新增/编辑服务项目 POST|PUT /merchant/service[/{id}]
export function saveService(data) {
    if (USE_MOCK) return mockSaveService(data)
    return data.id ? request.put(`/merchant/service/${data.id}`, data) : request.post('/merchant/service', data)
}

// 上下架 PUT /merchant/service/{id}/status
export function updateServiceStatus(id, status) {
    return USE_MOCK ? mockUpdateServiceStatus(id, status) : request.put(`/merchant/service/${id}/status`, { status })
}

// 经营数据 GET /merchant/stats?range
export function getMerchantStats(range = 'all') {
    return USE_MOCK ? mockGetMerchantStats(range) : request.get('/merchant/stats', { params: { range } })
}

// 管理端：全部服务项目 GET /admin/service?page&size
export function getAllServices(params = {}) {
    return USE_MOCK ? mockGetAllServices(params) : request.get('/admin/service', { params: { page: 0, size: 100, ...params } }).then(list)
}

// 管理端：查看指定服务商的服务 GET /admin/merchant/{id}/services
export function getMerchantServices(merchantId) {
    return USE_MOCK ? mockGetMerchantServices(merchantId) : request.get(`/admin/merchant/${merchantId}/services`).then(list)
}

// 管理端：强制下架/恢复服务项目 PUT /admin/service/{id}/status
export function adminUpdateServiceStatus(id, status) {
    return USE_MOCK ? mockAdminUpdateServiceStatus(id, status) : request.put(`/admin/service/${id}/status`, { status })
}
