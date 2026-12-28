import request from './request'
import {
    USE_MOCK,
    getWantBuys as mockGetWantBuys,
    publishWantBuy as mockPublishWantBuy,
    getWantBuyMatches as mockGetWantBuyMatches,
    updateWantBuy as mockUpdateWantBuy,
    closeWantBuy as mockCloseWantBuy,
    getMyWantBuys as mockGetMyWantBuys
} from './mock'

function list(res) {
    return Array.isArray(res) ? res : (res?.content ?? [])
}

// 求购广场 GET /want-buy?page&size
export function getWantBuys(params = {}) {
    return USE_MOCK ? mockGetWantBuys(params) : request.get('/want-buy', { params: { page: 0, size: 100, ...params } }).then(list)
}

// 我的求购 GET /want-buy/mine?page&size
export function getMyWantBuys(params = {}) {
    return USE_MOCK ? mockGetMyWantBuys(params) : request.get('/want-buy/mine', { params: { page: 0, size: 100, ...params } }).then(list)
}

export function publishWantBuy(data) {
    return USE_MOCK ? mockPublishWantBuy(data) : request.post('/want-buy', data)
}

// 求购匹配结果 GET /want-buy/{id}/matches
export function getWantBuyMatches(id) {
    return USE_MOCK ? mockGetWantBuyMatches(id) : request.get(`/want-buy/${id}/matches`).then(list)
}

export function updateWantBuy(id, data) {
    return USE_MOCK ? mockUpdateWantBuy(id, data) : request.put(`/want-buy/${id}`, data)
}

export function closeWantBuy(id) {
    return USE_MOCK ? mockCloseWantBuy(id) : request.put(`/want-buy/${id}/close`)
}
