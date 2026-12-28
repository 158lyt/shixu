import request from './request'
import {
    USE_MOCK,
    mockGetGoodsList,
    mockGetGoodsDetail,
    mockPublishGoods,
    updateMyGoods as mockUpdateMyGoods,
    getMyGoods as mockGetMyGoods,
    getMyGoodsDetail as mockGetMyGoodsDetail,
    updateGoodsStatus as mockUpdateGoodsStatus,
    canOfflineGoods as mockCanOfflineGoods,
    getRecommendations as mockGetRecommendations,
    getHotRecommendations as mockGetHotRecommendations,
    getSellerReviews as mockGetSellerReviews,
    getSimilarGoods as mockGetSimilarGoods,
    addCollect as mockAddCollect,
    removeCollect as mockRemoveCollect,
    isCollected as mockIsCollected,
    getCollects as mockGetCollects,
    getCollectsPage as mockGetCollectsPage,
    cancelCollect as mockCancelCollect
} from './mock'

// 分页列表统一在 api 层取 content，页面拿到的直接是数组
function list(res) {
    return Array.isArray(res) ? res : (res?.content ?? [])
}

export function getGoodsList(params) {
    return USE_MOCK ? mockGetGoodsList(params) : request.get('/goods', { params })
}

export function getGoodsDetail(id) {
    return USE_MOCK ? mockGetGoodsDetail(id) : request.get(`/goods/${id}`)
}

export function publishGoods(data) {
    return USE_MOCK ? mockPublishGoods(data) : request.post('/goods', data)
}

export function updateMyGoods(id, data) {
    return USE_MOCK ? mockUpdateMyGoods(id, data) : request.put(`/goods/${id}`, data)
}

export function getMyGoods(params = {}) {
    return USE_MOCK ? mockGetMyGoods(params) : request.get('/goods/mine', { params }).then(list)
}

export function getMyGoodsDetail(id) {
    return USE_MOCK ? mockGetMyGoodsDetail(id) : request.get(`/goods/${id}`)
}

export function updateGoodsStatus(id, status) {
    return USE_MOCK ? mockUpdateGoodsStatus(id, status) : request.put(`/goods/${id}/status`, { status })
}

export function canOfflineGoods(id) {
    return USE_MOCK ? mockCanOfflineGoods(id) : request.get(`/goods/${id}/can-offline`)
}

// GET /recommend/home → { items }
export function getRecommendations(limit = 4) {
    if (USE_MOCK) return mockGetRecommendations(limit)
    return request.get('/recommend/home', { params: { limit } }).then(res => res?.items || [])
}

// GET /recommend/hot → { items }（热门兜底）
export function getHotRecommendations(limit = 4) {
    if (USE_MOCK) return mockGetHotRecommendations(limit)
    return request.get('/recommend/hot', { params: { limit } }).then(res => res?.items || [])
}

// GET /evaluate/user/{userId}?page&size
export function getSellerReviews(userId, page = 0, size = 100) {
    return USE_MOCK
        ? mockGetSellerReviews(userId)
        : request.get(`/evaluate/user/${userId}`, { params: { page, size } }).then(list)
}

// GET /goods/{id}/similar?limit
export function getSimilarGoods(goodsId, limit = 4) {
    return USE_MOCK
        ? mockGetSimilarGoods(goodsId, limit)
        : request.get(`/goods/${goodsId}/similar`, { params: { limit } }).then(list)
}

// 收藏：关注类接口
export function addCollect(goods) {
    return USE_MOCK ? mockAddCollect(goods) : request.post(`/goods/${goods.id}/collect`)
}

export function removeCollect(goodsId) {
    return USE_MOCK ? mockRemoveCollect(goodsId) : request.delete(`/goods/${goodsId}/collect`)
}

export function isCollected(goodsId) {
    return USE_MOCK
        ? mockIsCollected(goodsId)
        : request.get(`/goods/${goodsId}/collected`).then(res => (typeof res === 'boolean' ? res : !!res?.collected))
}

// GET /goods/collect/my?page&size
export function getCollects(params = {}) {
    return USE_MOCK ? mockGetCollects(params) : request.get('/goods/collect/my', { params: { page: 0, size: 100, ...params } }).then(list)
}

export function getCollectsPage(page = 0, size = 5) {
    return USE_MOCK ? mockGetCollectsPage(page, size) : request.get('/goods/collect/my', { params: { page, size } })
}

export function cancelCollect(id) {
    return USE_MOCK ? mockCancelCollect(id) : request.delete(`/goods/${id}/collect`)
}
