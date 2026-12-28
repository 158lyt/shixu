import { defineStore } from 'pinia'
import { login as loginApi, getProfile, logout as logoutApi } from '@/api/user'

export const useUserStore = defineStore('user', {
    // 状态：全站共享的登录数据；role / merchantStatus 由后端 /user/me 返回
    state: () => ({
        token: localStorage.getItem('token') || '',
        userInfo: null,
        role: 'STUDENT',
        merchantStatus: 'NONE'
    }),
    getters: {
        isLoggedIn: state => !!state.token,
        isAdmin: state => state.role === 'ADMIN',
        isStudent: state => state.role === 'STUDENT',
        isVerified: state => String(state.userInfo?.realNameStatus || '').toUpperCase() === 'APPROVED',
        isMerchantApproved: state => state.role === 'MERCHANT' && state.merchantStatus === 'APPROVED',
        // 学生可发布：需登录 + 已实名 + 账号未被封禁；服务商是学生升级而来，同样保留发布能力
        canPublish: state => state.role !== 'ADMIN'
            && !!state.token
            && String(state.userInfo?.realNameStatus || '').toUpperCase() === 'APPROVED'
            && String(state.userInfo?.status || 'NORMAL').toUpperCase() !== 'BANNED'
    },
    actions: {
        async login(data) {
            const res = await loginApi(data)   // 返回 { token, user } 或 token 字符串
            this.token = typeof res === 'string' ? res : (res?.token || '')
            localStorage.setItem('token', this.token)
            if (typeof res === 'object' && res?.user) {
                this.userInfo = res.user
                this.role = String(res.user.role || 'STUDENT').toUpperCase()
                this.merchantStatus = String(res.user.merchantStatus || 'NONE').toUpperCase()
            }
            try { await this.loadProfile() } catch (e) { /* 资料拉取失败不影响登录 */ }
        },
        async loadProfile() {
            if (!this.token) return
            const profile = await getProfile()
            if (!profile) return
            this.userInfo = profile
            this.role = String(profile.role || 'STUDENT').toUpperCase()
            this.merchantStatus = String(profile.merchantStatus || 'NONE').toUpperCase()
        },
        async logout() {
            try { await logoutApi() } catch (e) { /* 退出失败也本地清理 */ }
            this.token = ''
            this.userInfo = null
            this.role = 'STUDENT'
            this.merchantStatus = 'NONE'
            localStorage.removeItem('token')
        }
    }
})
