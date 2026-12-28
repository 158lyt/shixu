import request from './request'
import {
    USE_MOCK,
    getMessages as mockGetMessages,
    getUnreadCount as mockGetUnreadCount,
    readMessage as mockReadMessage,
    readAllMessages as mockReadAllMessages,
    getPublishedNotices as mockGetPublishedNotices
} from './mock'

function list(res) {
    return Array.isArray(res) ? res : (res?.content ?? [])
}

// 我的站内消息 GET /notice/my?page&size（api 取 content）
export function getMessages(params = {}) {
    return USE_MOCK ? mockGetMessages(params) : request.get('/notice/my', { params: { page: 0, size: 100, ...params } }).then(list)
}

// 未读数量 GET /unread-count
export function getUnreadCount() {
    return USE_MOCK ? mockGetUnreadCount() : request.get('/notice/unread-count').then(res => (typeof res === 'number' ? res : (res?.count ?? 0)))
}

// 标记已读 PUT /notice/read/{id}
export function readMessage(id) {
    return USE_MOCK ? mockReadMessage(id) : request.put(`/notice/${id}/read`)
}

// 全部标为已读 PUT /notice/read-all
export function readAllMessages() {
    return USE_MOCK ? mockReadAllMessages() : request.put('/notice/read-all')
}

// 可查看的已发布公告 GET /notice/announcements?page&size
export function getPublishedNotices(params = {}) {
    return USE_MOCK
        ? mockGetPublishedNotices(params)
        : request.get('/notice/announcements', { params: { page: 0, size: 100, ...params } }).then(list)
}
