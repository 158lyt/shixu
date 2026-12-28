// 轻提示：不依赖任何组件库，页面里直接 notify('已保存', 'success')
let host = null

function ensureHost() {
    if (!host || !document.body.contains(host)) {
        host = document.createElement('div')
        host.className = 'toast-host'
        document.body.appendChild(host)
    }
    return host
}

export function notify(message, type = 'info', duration = 2200) {
    if (!message) return
    const el = document.createElement('div')
    el.className = `toast toast-${type}`
    el.textContent = message
    ensureHost().appendChild(el)
    setTimeout(() => {
        el.style.transition = 'opacity .2s'
        el.style.opacity = '0'
        setTimeout(() => el.remove(), 220)
    }, duration)
}

// 统一错误提示：接口返回的 Error.message 直接展示
export function notifyError(err, fallback = '操作失败，请稍后重试') {
    notify((err && err.message) || fallback, 'error', 2600)
}
