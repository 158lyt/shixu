import request from './request'
import {
    USE_MOCK,
    getAdminTodo as mockGetAdminTodo,
    getAdminUsers as mockGetAdminUsers,
    auditUser as mockAuditUser,
    warnUser as mockWarnUser,
    handleViolation as mockHandleViolation,
    getAdminMerchants as mockGetAdminMerchants,
    auditMerchant as mockAuditMerchant,
    getAuditGoods as mockGetAuditGoods,
    auditGoods as mockAuditGoods,
    forceOfflineGoods as mockForceOfflineGoods,
    getReports as mockGetReports,
    handleReport as mockHandleReport,
    getAdminStats as mockGetAdminStats,
    getNotices as mockGetNotices,
    saveNotice as mockSaveNotice,
    withdrawNotice as mockWithdrawNotice,
    getLogs as mockGetLogs,
    getLoginLogs as mockGetLoginLogs,
    getBackups as mockGetBackups,
    refreshCache as mockRefreshCache,
    backupData as mockBackupData
} from './mock'

function list(res) {
    return Array.isArray(res) ? res : (res?.content ?? [])
}

// 管理端首页待办 GET /admin/todo
export function getAdminTodo() {
    return USE_MOCK ? mockGetAdminTodo() : request.get('/admin/todo')
}

// 用户与实名审核
export function getAdminUsers(params = {}) {
    return USE_MOCK ? mockGetAdminUsers(params) : request.get('/admin/user', { params: { page: 0, size: 100, ...params } }).then(list)
}

export function auditUser(id, verifyStatus, remark = '') {
    return USE_MOCK ? mockAuditUser(id, verifyStatus, remark) : request.put(`/admin/user/${id}/verify`, { verifyStatus, remark })
}

export function warnUser(id, content) {
    return USE_MOCK ? mockWarnUser(id, content) : request.post(`/admin/user/${id}/warn`, { remark: content })
}

export function handleViolation(id, accountStatus, remark = '') {
    return USE_MOCK ? mockHandleViolation(id, accountStatus, remark) : request.put(`/admin/user/${id}/status`, { accountStatus, remark })
}

// 服务商审核
export function getAdminMerchants(params = {}) {
    return USE_MOCK ? mockGetAdminMerchants(params) : request.get('/admin/merchant', { params: { page: 0, size: 100, ...params } }).then(list)
}

export function auditMerchant(id, status, remark = '') {
    return USE_MOCK ? mockAuditMerchant(id, status, remark) : request.put(`/admin/merchant/${id}/audit`, { status, remark })
}

// 物品审核
export function getAuditGoods(params = {}) {
    return USE_MOCK ? mockGetAuditGoods(params) : request.get('/admin/goods/audit', { params: { page: 0, size: 100, ...params } }).then(list)
}

export function auditGoods(id, status, reason = '') {
    return USE_MOCK ? mockAuditGoods(id, status, reason) : request.put(`/admin/goods/${id}/audit`, { status, reason })
}

export function forceOfflineGoods(id, reason = '') {
    return USE_MOCK ? mockForceOfflineGoods(id, reason) : request.put(`/admin/goods/${id}/offline`, { reason })
}

// 举报处理：action = RESOLVED(成立) / DISMISSED(驳回)
export function getReports(params = {}) {
    return USE_MOCK ? mockGetReports(params) : request.get('/admin/report', { params: { page: 0, size: 100, ...params } }).then(list)
}

export function handleReport(id, result, action = 'RESOLVED', punishAction = 'NONE') {
    return USE_MOCK
        ? mockHandleReport(id, result, action, punishAction)
        : request.put(`/admin/report/${id}`, { action, result, punishAction })
}

// 统计 GET /admin/stats?range
export function getAdminStats(range = 'month') {
    return USE_MOCK ? mockGetAdminStats(range) : request.get('/admin/stats', { params: { range } })
}

// 统计导出 GET /admin/stats/export（返回 CSV 文件）
export function exportAdminStats(range = 'month') {
    if (USE_MOCK) {
        return Promise.resolve(mockGetAdminStats(range)).then(s => {
            const rows = [
                ['指标', '数值'],
                ['注册用户', s.registerCount ?? 0],
                ['活跃用户', s.activeCount ?? 0],
                ['物品总量', s.goodsCount ?? 0],
                ['完成交易', s.dealCount ?? 0],
                ['服务完成单', s.merchantDeals ?? 0]
            ]
            ;(s.modes || []).forEach(m => rows.push([m.name || m.tradeMode || '流转方式', m.count ?? 0]))
            const csv = rows.map(r => r.map(v => String(v).replace(/"/g, '""')).map(v => '"' + v + '"').join(',')).join('\r\n')
            return new Blob(['\ufeff' + csv], { type: 'text/csv;charset=utf-8' })
        })
    }
    return request.get('/admin/stats/export', { params: { range }, responseType: 'blob' })
}

// 公告管理
export function getNotices(params = {}) {
    return USE_MOCK ? mockGetNotices(params) : request.get('/admin/notice', { params: { page: 0, size: 100, ...params } }).then(list)
}

export function saveNotice(data) {
    return USE_MOCK ? mockSaveNotice(data) : request.post('/admin/notice', data)
}

export function withdrawNotice(id) {
    return USE_MOCK ? mockWithdrawNotice(id) : request.put(`/admin/notice/${id}/withdraw`)
}

// 操作日志 / 系统维护
export function getLogs(params = {}) {
    return USE_MOCK ? mockGetLogs(params) : request.get('/admin/log', { params: { page: 0, size: 100, ...params } }).then(list)
}

export function refreshCache() {
    return USE_MOCK ? mockRefreshCache() : request.post('/admin/cache/refresh')
}

export function backupData() {
    return USE_MOCK ? mockBackupData() : request.post('/admin/backup')
}

export function getLoginLogs(params = {}) {
    return USE_MOCK ? mockGetLoginLogs(params) : request.get('/admin/login-log', { params: { page: 0, size: 100, ...params } }).then(list)
}

export function getBackups(params = {}) {
    return USE_MOCK ? mockGetBackups(params) : request.get('/admin/backup', { params: { page: 0, size: 100, ...params } }).then(list)
}
