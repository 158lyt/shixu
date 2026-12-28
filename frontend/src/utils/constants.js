// 全站统一的枚举文案与选项（枚举值与《拾序-数据库设计》保持一致，便于联调）
// 列表筛选、编辑表单、状态标签共用同一份；后端接口就绪后无需再改页面取值
export const CATEGORIES = [
    { value: 'TEXTBOOK', label: '书籍教材' },
    { value: 'ELECTRONICS', label: '数码电子' },
    { value: 'SPORTS', label: '运动器材' },
    { value: 'DAILY', label: '生活用品' },
    { value: 'BEAUTY', label: '美妆个护' },
    { value: 'FURNITURE', label: '家具家居' }
]

export const CONDITIONS = [
    { value: 'BRAND_NEW', label: '全新' },
    { value: 'LIKE_NEW', label: '九成新' },
    { value: 'SLIGHT_WEAR', label: '成色良好' },
    { value: 'WELL_USED', label: '有使用痕迹' }
]

export const TRADE_MODES = [
    { value: 'SELL', label: '出售' },
    { value: 'RENT', label: '出租' },
    { value: 'EXCHANGE', label: '置换' },
    { value: 'DONATE', label: '赠送' }
]

export const RENT_UNITS = [
    { value: 'DAY', label: '天' },
    { value: 'WEEK', label: '周' },
    { value: 'MONTH', label: '月' }
]


export const CAMPUSES = [
    { value: 'HANGKONG', label: '航空港校区' },
    { value: 'LONGQUAN', label: '龙泉校区' }
]

// 押金固定文案：平台仅作记录，不涉及资金托管
export const DEPOSIT_TIP = '押金由双方线下支付与退还，平台仅作记录'

// 航空港校区宿舍楼栋选项（1-21 号楼）
export const BUILDINGS = Array.from({ length: 21 }, (_, i) => `${i + 1}号楼`)

export const COLLEGES = [
    '计算机学院', '外国语学院', '经济管理学院', '法学院',
    '文学与新闻传播学院', '数学学院', '电气工程学院', '其他'
]

// 举报原因（report.category 枚举）
export const REPORT_REASONS = [
    { value: 'FAKE', label: '虚假信息' },
    { value: 'PROHIBITED', label: '违禁物品' },
    { value: 'FRAUD', label: '诈骗' },
    { value: 'ABUSE', label: '骚扰辱骂' },
    { value: 'BREACH', label: '信息泄露' },
    { value: 'OVERCHARGE', label: '乱收费' },
    { value: 'OTHER', label: '其他' }
]

const TARGET_TYPES = [
    { value: 'GOODS', label: '闲置物品' },
    { value: 'MERCHANT', label: '服务商' },
    { value: 'USER', label: '用户' },
    { value: 'EVALUATE', label: '评价' },
    { value: 'CHAT', label: '聊天记录' },
    { value: 'APPOINT', label: '预约' }
]

// 状态文案：页面统一用 <span class="status s-xxx">{{ GOODS_STATUS[status] }}</span>
export const GOODS_STATUS = {
    PENDING: '待审核',
    ON_SALE: '在售',
    RESERVED: '已预约',
    COMPLETED: '已完成',
    OFFLINE: '已下架',
    REJECTED: '已驳回'
}

export const APPOINT_STATUS = {
    PENDING: '待确认',
    CONFIRMED: '已确认',
    COMPLETED: '已完成',
    CANCELLED: '已取消',
    EXPIRED: '已失效'
}


export const APPOINT_STAGE = {
    HANDOVER: '待交付',
    IN_USE: '使用中',
    RETURNING: '归还中'
}


export const VERIFY_STATUS = {
    NONE: '未认证',
    PENDING: '待审核',
    APPROVED: '已通过',
    REJECTED: '已驳回'
}





export const NOTICE_TYPES = {
    MATCH: '撮合',
    APPOINT: '预约',
    EVALUATE: '评价',
    SYSTEM: '系统'
}

export const SERVICE_CATEGORIES = [
    { value: 'MOVING', label: '搬家搬运' },
    { value: 'REPAIR', label: '维修' },
    { value: 'CLEANING', label: '清洗' },
    { value: 'RECYCLE', label: '回收' },
    { value: 'OTHER', label: '其他' }
]


export const OPER_ACTIONS = {
    AUDIT_REALNAME: '实名审核',
    AUDIT_GOODS: '物品审核',
    AUDIT_MERCHANT: '入驻审核',
    PUNISH_USER: '处罚/恢复用户',
    HANDLE_REPORT: '处理举报',
    OFFLINE_GOODS: '强制下架物品',
    OFFLINE_SERVICE: '强制下架服务项目',
    SUSPEND_MERCHANT: '服务商停业整顿',
    RESTORE_MERCHANT: '服务商恢复营业',
    PUBLISH_ANNOUNCEMENT: '发布公告',
    WITHDRAW_ANNOUNCEMENT: '撤回公告',
    REFRESH_CACHE: '刷新缓存',
    BACKUP_DATA: '备份数据'
}

// 角色文案
export const ROLE_MAP = { STUDENT: '学生', MERCHANT: '服务商', ADMIN: '管理员' }

// 把枚举数组转成 { value: label } 映射，方便只读展示
const toMap = list => list.reduce((acc, item) => { acc[item.value] = item.label; return acc }, {})
export const CATEGORY_MAP = toMap(CATEGORIES)
export const TRADE_MODE_MAP = toMap(TRADE_MODES)
export const CONDITION_MAP = toMap(CONDITIONS)
export const CAMPUS_MAP = toMap(CAMPUSES)
export const REPORT_REASON_MAP = toMap(REPORT_REASONS)
export const TARGET_TYPE_MAP = toMap(TARGET_TYPES)
export const RENT_UNIT_MAP = toMap(RENT_UNITS)
