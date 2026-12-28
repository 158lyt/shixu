import request from './request'
import {
    USE_MOCK,
    getChatSession as mockGetChatSession,
    getChatPage as mockGetChatPage,
    sendChat as mockSendChat,
    startChatWithSeller as mockStartChatWithSeller,
    getChatSessions as mockGetChatSessions
} from './mock'

// 我的会话列表 GET /chat/sessions
export function getChatSessions() {
    return USE_MOCK ? mockGetChatSessions() : request.get('/chat/sessions')
}

// 会话信息 GET /chat/session/{sessionId}
export function getChatSession(sessionId) {
    return USE_MOCK ? mockGetChatSession(sessionId) : request.get(`/chat/session/${sessionId}`)
}

// 消息分页 GET /chat/messages?sessionId&page&size（保持分页对象）
export function getChatPage(sessionId, page = 0, size = 10) {
    return USE_MOCK
        ? mockGetChatPage(sessionId, page, size)
        : request.get('/chat/messages', { params: { sessionId, page, size } })
}

// 发送消息 POST /chat/messages
export function sendChat(sessionId, text, type = 'TEXT') {
    return USE_MOCK ? mockSendChat(sessionId, text, type) : request.post('/chat/messages', { sessionId, content: text, msgType: type })
}

// 发起会话 POST /chat/session { goodsId, peerId } → sessionId
export function startChatSession({ goodsId, peerId } = {}) {
    return USE_MOCK
        ? mockStartChatWithSeller({ id: goodsId || '', userId: peerId || '', sellerName: '对方', title: '' })
        : request.post('/chat/session', { goodsId: goodsId || undefined, peerId: peerId || undefined }).then(res => res?.sessionId ?? res)
}

// 联系卖家：POST /chat/session { goodsId } → sessionId
export function startChatWithSeller(goods) {
    return USE_MOCK ? mockStartChatWithSeller(goods) : request.post('/chat/session', { goodsId: goods.id }).then(res => res?.sessionId ?? res)
}
