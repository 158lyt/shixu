import request from './request'
import {
    USE_MOCK,
    createAppoint as mockCreateAppoint,
    createServiceAppoint as mockCreateServiceAppoint,
    getAppoints as mockGetAppoints,
    getServiceAppoints as mockGetServiceAppoints,
    getMyServiceAppoints as mockGetMyServiceAppoints,
    getAppointDetail as mockGetAppointDetail,
    confirmAppoint as mockConfirmAppoint,
    cancelAppoint as mockCancelAppoint,
    cancelServiceAppoint as mockCancelServiceAppoint,
    rescheduleAppoint as mockRescheduleAppoint,
    respondReschedule as mockRespondReschedule,
    completeAppoint as mockCompleteAppoint,
    getFulfillment as mockGetFulfillment
} from './mock'

function list(res) {
    return Array.isArray(res) ? res : (res?.content ?? [])
}

// 发起物品预约 POST /appoint
export function createAppoint(data) {
    return USE_MOCK ? mockCreateAppoint(data) : request.post('/appoint', data)
}

// 发起服务预约 POST /appoint/service
export function createServiceAppoint(data) {
    return USE_MOCK ? mockCreateServiceAppoint(data) : request.post('/appoint/service', data)
}

// 我的物品预约 GET /appoint/my?kind=goods&page&size
export function getAppoints(params = {}) {
    return USE_MOCK ? mockGetAppoints(params) : request.get('/appoint/my', { params: { kind: 'goods', page: 0, size: 100, ...params } }).then(list)
}

// 服务商收到的服务预约 GET /appoint/my?side=to&kind=service
export function getServiceAppoints(params = {}) {
    return USE_MOCK ? mockGetServiceAppoints(params) : request.get('/appoint/my', { params: { side: 'to', kind: 'service', page: 0, size: 100, ...params } }).then(list)
}

// 学生端：我的服务预约 GET /appoint/my?kind=service
export function getMyServiceAppoints(params = {}) {
    return USE_MOCK ? mockGetMyServiceAppoints(params) : request.get('/appoint/my', { params: { side: 'from', kind: 'service', page: 0, size: 100, ...params } }).then(list)
}

export function getAppointDetail(id) {
    return USE_MOCK ? mockGetAppointDetail(id) : request.get(`/appoint/${id}`)
}

// 卖家/服务商确认预约 PUT /appoint/{id}/confirm
export function confirmAppoint(id) {
    return USE_MOCK ? mockConfirmAppoint(id) : request.put(`/appoint/${id}/confirm`)
}

// 接收方拒绝预约 PUT /appoint/{id}/reject（服务商拒绝时必填原因）
export function rejectAppoint(id, reason = '') {
    if (USE_MOCK) {
        // mock：拒绝按取消处理，记录原因
        return (id && id.startsWith('sa') ? mockCancelServiceAppoint(id, reason || '商家拒绝预约') : mockCancelAppoint(id, reason || '拒绝预约'))
    }
    return request.put(`/appoint/${id}/reject`, { reason })
}

// 取消预约 PUT /appoint/{id}/cancel（必填原因）
export function cancelAppoint(id, reason) {
    return USE_MOCK ? mockCancelAppoint(id, reason) : request.put(`/appoint/${id}/cancel`, { reason })
}

export function cancelServiceAppoint(id, reason) {
    return USE_MOCK ? mockCancelServiceAppoint(id, reason) : request.put(`/appoint/${id}/cancel`, { reason })
}

// 发起改期 PUT /appoint/{id}/reschedule
export function rescheduleAppoint(id, time, place) {
    return USE_MOCK ? mockRescheduleAppoint(id, time, place) : request.put(`/appoint/${id}/reschedule`, { time, place })
}

// 对方回应改期 PUT /appoint/{id}/reschedule/respond
export function respondReschedule(id, accept) {
    return USE_MOCK ? mockRespondReschedule(id, accept) : request.put(`/appoint/${id}/reschedule/respond`, { accept })
}

// 完成履约 PUT /appoint/{id}/complete
export function completeAppoint(id, fulfillment) {
    return USE_MOCK ? mockCompleteAppoint(id, fulfillment) : request.put(`/appoint/${id}/complete`, fulfillment)
}

export function getFulfillment(id) {
    return USE_MOCK ? mockGetFulfillment(id) : request.get(`/appoint/${id}/fulfillment`)
}
