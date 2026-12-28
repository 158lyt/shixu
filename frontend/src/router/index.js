import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'
import LoginView from '@/views/LoginView.vue'
import RegisterView from '@/views/RegisterView.vue'
import VerifyView from '@/views/VerifyView.vue'
import GoodsListView from '@/views/GoodsListView.vue'
import GoodsDetailView from '@/views/GoodsDetailView.vue'
import PublishView from '@/views/PublishView.vue'
import ProfileView from '@/views/ProfileView.vue'
import MyGoodsView from '@/views/MyGoodsView.vue'
import MyOrdersView from '@/views/MyOrdersView.vue'
import CollectView from '@/views/CollectView.vue'
import MessageView from '@/views/MessageView.vue'
import ChatView from '@/views/ChatView.vue'
import EvaluateView from '@/views/EvaluateView.vue'
import WantBuyView from '@/views/WantBuyView.vue'
import ServicesView from '@/views/ServicesView.vue'
import AppointDetailView from '@/views/AppointDetailView.vue'
import MyReportsView from '@/views/MyReportsView.vue'
import MerchantApplyView from '@/views/MerchantApplyView.vue'
import MerchantServicesView from '@/views/MerchantServicesView.vue'
import MerchantAppointsView from '@/views/MerchantAppointsView.vue'
import MerchantReviewsView from '@/views/MerchantReviewsView.vue'
import MerchantStatsView from '@/views/MerchantStatsView.vue'
import AdminHomeView from '@/views/AdminHomeView.vue'
import AdminUsersView from '@/views/AdminUsersView.vue'
import AdminMerchantsView from '@/views/AdminMerchantsView.vue'
import AdminContentView from '@/views/AdminContentView.vue'
import AdminReportsView from '@/views/AdminReportsView.vue'
import AdminStatsView from '@/views/AdminStatsView.vue'
import AdminSystemView from '@/views/AdminSystemView.vue'
import NotFoundView from '@/views/NotFoundView.vue'

const routes = [
    { path: '/', redirect: '/goods' },
    { path: '/login', component: LoginView, meta: { title: '登录' } },
    { path: '/register', component: RegisterView, meta: { title: '注册' } },
    { path: '/verify', component: VerifyView, meta: { requiresAuth: true, title: '实名认证' } },
    { path: '/goods', component: GoodsListView, meta: { title: '闲置广场' } },
    { path: '/goods/:id', component: GoodsDetailView, meta: { title: '物品详情' } },
    { path: '/publish', component: PublishView, meta: { requiresAuth: true, title: '发布闲置' } },
    { path: '/profile', component: ProfileView, meta: { requiresAuth: true, title: '个人主页' } },
    { path: '/my-goods', component: MyGoodsView, meta: { requiresAuth: true, title: '我的发布' } },
    { path: '/orders', component: MyOrdersView, meta: { requiresAuth: true, title: '我的预约' } },
    { path: '/collect', component: CollectView, meta: { requiresAuth: true, title: '我的收藏' } },
    { path: '/messages', component: MessageView, meta: { requiresAuth: true, title: '消息中心' } },
    { path: '/chat/:id', component: ChatView, meta: { requiresAuth: true, title: '会话' } },
    { path: '/evaluate/:id', component: EvaluateView, meta: { requiresAuth: true, title: '评价' } },
    { path: '/want-buy', component: WantBuyView, meta: { title: '求购广场' } },
    { path: '/services', component: ServicesView, meta: { title: '校园服务' } },
    { path: '/appoint/:id', component: AppointDetailView, meta: { requiresAuth: true, title: '预约详情' } },
    { path: '/my-reports', component: MyReportsView, meta: { requiresAuth: true, title: '我的举报' } },

    // 服务商端入口：按入驻状态自动去入驻申请或服务管理（守卫统一处理）
    { path: '/merchant', redirect: '/merchant/services' },
    { path: '/merchant/apply', component: MerchantApplyView, meta: { role: 'MERCHANT', title: '服务商入驻' } },
    { path: '/merchant/services', component: MerchantServicesView, meta: { role: 'MERCHANT', title: '服务管理' } },
    { path: '/merchant/appoints', component: MerchantAppointsView, meta: { role: 'MERCHANT', title: '预约处理' } },
    { path: '/merchant/reviews', component: MerchantReviewsView, meta: { role: 'MERCHANT', title: '评价回复' } },
    { path: '/merchant/stats', component: MerchantStatsView, meta: { role: 'MERCHANT', title: '经营数据' } },

    // 管理后台（联调时由后端按角色把关）
    { path: '/admin', component: AdminHomeView, meta: { role: 'ADMIN', requiresAuth: true, title: '管理后台' } },
    { path: '/admin/users', component: AdminUsersView, meta: { role: 'ADMIN', requiresAuth: true, title: '用户管理' } },
    { path: '/admin/merchants', component: AdminMerchantsView, meta: { role: 'ADMIN', requiresAuth: true, title: '服务商管理' } },
    { path: '/admin/content', component: AdminContentView, meta: { role: 'ADMIN', requiresAuth: true, title: '内容审核' } },
    { path: '/admin/reports', component: AdminReportsView, meta: { role: 'ADMIN', requiresAuth: true, title: '举报处理' } },
    { path: '/admin/stats', component: AdminStatsView, meta: { role: 'ADMIN', requiresAuth: true, title: '数据统计' } },
    { path: '/admin/system', component: AdminSystemView, meta: { role: 'ADMIN', requiresAuth: true, title: '系统维护' } },

    { path: '/:pathMatch(.*)*', component: NotFoundView, meta: { title: '页面不存在' } }
]

const router = createRouter({
    history: createWebHistory(),
    routes,
    scrollBehavior() {
        return { top: 0 }
    }
})

router.beforeEach(async (to, from, next) => {
    const token = localStorage.getItem('token')
    // 需要登录的页面：未登录跳登录页并记录来源
    if (to.meta.requiresAuth && !token) {
        next({ path: '/login', query: { redirect: to.fullPath } })
        return
    }
    const userStore = useUserStore()
    // 刷新页面时先恢复用户角色，避免守卫误判
    if (token && !userStore.userInfo) {
        try { await userStore.loadProfile() } catch (e) { /* 后端未启动时忽略 */ }
    }
    // 已登录用户访问登录/注册页，直接回首页
    if (token && (to.path === '/login' || to.path === '/register')) {
        next(userStore.role === 'ADMIN' ? '/admin' : '/goods')
        return
    }
    // 管理后台：仅管理员可进
    if (to.meta.role === 'ADMIN' && userStore.role !== 'ADMIN') {
        next('/goods')
        return
    }
    // 服务商后台：管理员不可进；未入驻/待审核/驳回统一去入驻页
    if (to.meta.role === 'MERCHANT') {
        if (userStore.role === 'ADMIN') {
            next('/goods')
            return
        }
        // 管理员审核通过学生入驻后，本地角色可能还没刷新；进入服务商后台前再拉取一次资料
        if (token) {
            try { await userStore.loadProfile() } catch (e) { /* 忽略，沿用本地资料 */ }
        }
        const approved = userStore.role === 'MERCHANT' && userStore.merchantStatus === 'APPROVED'
        if (to.path === '/merchant/apply') {
            if (approved) next('/merchant/services')
            else next()
            return
        }
        if (!approved) {
            next('/merchant/apply')
            return
        }
    }
    // 管理员只读浏览广场：可以看广场/详情/服务/求购等公开页面，但不能进入个人与操作类页面
    if (userStore.role === 'ADMIN') {
        const adminBlocked = ['/publish', '/verify', '/profile', '/orders', '/collect', '/messages', '/chat', '/evaluate', '/my-reports', '/appoint', '/merchant']
        if (adminBlocked.some(p => to.path === p || to.path.startsWith(p + '/'))) {
            next('/goods')
            return
        }
    }
    next()
})

// 页面标题：便于浏览器标签与历史记录识别
router.afterEach(to => {
    const title = to.meta.title
    document.title = title ? `${title} - 拾序` : '拾序 · 高校闲置流转与智慧匹配平台'
})

export default router
