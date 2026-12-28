import request from './request'
import {
    USE_MOCK,
    submitReport as mockSubmitReport,
    getMyReports as mockGetMyReports
} from './mock'

function list(res) {
    return Array.isArray(res) ? res : (res?.content ?? [])
}

// 提交举报 POST /report
export function submitReport(data) {
    return USE_MOCK ? mockSubmitReport(data) : request.post('/report', data)
}

// 我提交的举报 GET /report/mine?page&size
export function getMyReports(params = {}) {
    return USE_MOCK ? mockGetMyReports(params) : request.get('/report/mine', { params: { page: 0, size: 100, ...params } }).then(list)
}
