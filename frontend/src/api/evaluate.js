import request from './request'
import {
    USE_MOCK,
    hasEvaluated as mockHasEvaluated,
    hasServiceEvaluated as mockHasServiceEvaluated,
    getEvaluateCheck as mockGetEvaluateCheck,
    submitEvaluate as mockSubmitEvaluate,
    submitServiceEvaluate as mockSubmitServiceEvaluate,
    getServiceReviews as mockGetServiceReviews,
    replyServiceReview as mockReplyServiceReview,
    getMyReceivedEvaluates as mockGetMyReceivedEvaluates
} from './mock'

function list(res) {
    return Array.isArray(res) ? res : (res?.content ?? [])
}

// 评价资格与截止时间 GET /evaluate/check/{appointId}
export function getEvaluateCheck(appointId) {
    if (USE_MOCK) return mockGetEvaluateCheck(appointId)
    return request.get(`/evaluate/check/${appointId}`)
}

export function hasEvaluated(appointId) {
    if (USE_MOCK) return mockHasEvaluated(appointId)
    return getEvaluateCheck(appointId).then(res => (typeof res === 'boolean' ? res : !!res?.evaluated))
}

export function hasServiceEvaluated(appointId) {
    if (USE_MOCK) return mockHasServiceEvaluated(appointId)
    return getEvaluateCheck(appointId).then(res => (typeof res === 'boolean' ? res : !!res?.evaluated))
}

// 提交评价 POST /evaluate（物品与服务统一）
export function submitEvaluate(data) {
    return USE_MOCK ? mockSubmitEvaluate(data) : request.post('/evaluate', data)
}

export function submitServiceEvaluate(data) {
    return USE_MOCK ? mockSubmitServiceEvaluate(data) : request.post('/evaluate', data)
}

// 服务商收到的评价 GET /evaluate/merchant?page&size
export function getServiceReviews(params = {}) {
    return USE_MOCK ? mockGetServiceReviews(params) : request.get('/evaluate/merchant', { params: { page: 0, size: 100, ...params } }).then(list)
}

// 我收到的评价 GET /evaluate/my/received?page&size
export function getMyReceivedEvaluates(params = {}) {
    return USE_MOCK ? mockGetMyReceivedEvaluates(params) : request.get('/evaluate/my/received', { params: { page: 0, size: 100, ...params } }).then(list)
}

// 服务商回复评价 PUT /evaluate/{id}/reply
export function replyServiceReview(id, reply) {
    return USE_MOCK ? mockReplyServiceReview(id, reply) : request.put(`/evaluate/${id}/reply`, { reply })
}
