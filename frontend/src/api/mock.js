import request from './request'

// ============================================================
// 全站唯一的假数据开关
// 原型阶段为 true；后端接口就绪后只改这一处为 false，
// user.js / goods.js / 本文件里的所有接口自动切到真后端，页面不用改
// ============================================================
export const USE_MOCK = import.meta.env.VITE_USE_MOCK === 'true'

// 假登录账号（原型阶段用，联调时按后端 seed 数据替换）
// 三个演示账号（密码统一 123456）：学生张同学 / 陈同学（学生申请入驻并通过审核的服务商）/ 管理员
export const MOCK_ACCOUNTS = [
    { key: 'student', label: '学生', phone: '13800000001', email: 'zhang@campus.edu.cn', password: '123456', token: 'mock-token-student' },
    { key: 'merchant', label: '陈同学（服务商）', phone: '13800000002', email: 'chen@campus.edu.cn', password: '123456', token: 'mock-token-merchant' },
    { key: 'admin', label: '管理员', phone: '13800000099', email: 'admin@campus.edu.cn', password: '123456', token: 'mock-token-admin' }
]
// 兼容旧代码：默认学生演示账号
export const MOCK_ACCOUNT = { ...MOCK_ACCOUNTS[0] }

// 用户 ID 统一为 24 位十六进制，与后端 user._id 对齐（联调时按真实数据替换这里即可）
export const USER_IDS = {
    u1: '65a000000000000000000001',
    u2: '65a000000000000000000002',
    u3: '65a000000000000000000003',
    u4: '65a000000000000000000004',
    u5: '65a000000000000000000005',
    u6: '65a000000000000000000006',
    u7: '65a000000000000000000007',
    u8: '65a000000000000000000008',
    u9: '65a000000000000000000009',
    u10: '65a000000000000000000010',
    'u-m1': '65a000000000000000000011',
    'u-m2': '65a000000000000000000012',
    admin1: '65a000000000000000000099'
}

// 会话 ID：两个 userId 按字典序用下划线拼接（24 + 1 + 24 = 49 位，与 chat_record.sessionId 一致）
export const makeSessionId = (a, b) => [a, b].sort().join('_')

// 时间工具：统一 yyyy-MM-dd / yyyy-MM-dd HH:mm，保证 mock 数据随时钟演示
const pad2 = n => String(n).padStart(2, '0')
export function dateStr(d = new Date()) {
    return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`
}
export function nowDateTime() {
    const d = new Date()
    return `${dateStr(d)} ${pad2(d.getHours())}:${pad2(d.getMinutes())}`
}
export function addDays(date, n) {
    const d = new Date(date)
    if (Number.isNaN(d.getTime())) return ''
    d.setDate(d.getDate() + n)
    return dateStr(d)
}
// 评价信用分：对被评价方 (+/-)，规则 (score-3)*2
function creditTo(userId, score) {
    const delta = (Number(score) - 3) * 2
    if (!userId) return
    const u = mockAdminUsers.find(x => x.id === userId)
    if (u) u.creditScore = (u.creditScore || 100) + delta
    ;[mockZhangProfile, mockChenProfile].forEach(p => {
        if (userId === p.id) p.creditScore = (p.creditScore || 100) + delta
    })
}

// 学生演示账号：张同学
const mockZhangProfile = {
    "id": "65a000000000000000000001",
    "phone": "138****0001",
    "email": "zhang@campus.edu.cn",
    "nickname": "张同学",
    "bio": "大三 · 热爱闲置循环",
    "avatar": "",
    "school": "成都信息工程大学",
    "campus": "HANGKONG",
    "building": "3号楼",
    "college": "计算机学院",
    "studentNo": "2024010101",
    "realName": "张小明",
    "realNameStatus": "APPROVED",
    "realNameRejectReason": "",
    "realNameReviewedBy": "65a000000000000000000099",
    "realNameReviewedAt": "2026-12-20 10:00",
    "contact": "13800000001",
    "privacy": {
        "showBuilding": true,
        "showContact": true
    },
    "role": "STUDENT",
    "creditScore": 100,
    "status": "NORMAL",
    "statusReason": "",
    "statusUpdatedBy": "",
    "statusUpdatedAt": "",
    "createdAt": "2025-09-01 09:00",
    "lastLoginAt": "2026-12-27 10:00",
    "updatedAt": "2026-12-27 10:00"
}

// 服务商演示账号：陈同学——本来也是学生，提交入驻并通过审核后升级为服务商；
// 保留完整学生档案，因此发布、求购、预约、评价等学生功能全部照常可用
export const mockChenProfile = {
    "id": "65a000000000000000000011",
    "phone": "138****0002",
    "email": "chen@campus.edu.cn",
    "nickname": "陈同学",
    "bio": "大三 · 校园搬运与旧物回收",
    "avatar": "",
    "school": "成都信息工程大学",
    "campus": "HANGKONG",
    "building": "6号楼",
    "college": "计算机学院",
    "studentNo": "2024010104",
    "realName": "陈明",
    "realNameStatus": "APPROVED",
    "realNameRejectReason": "",
    "realNameReviewedBy": "65a000000000000000000099",
    "realNameReviewedAt": "2026-12-21 10:00",
    "contact": "13800000002",
    "privacy": {
        "showBuilding": true,
        "showContact": true
    },
    "role": "MERCHANT",
    "creditScore": 100,
    "status": "NORMAL",
    "statusReason": "",
    "statusUpdatedBy": "",
    "statusUpdatedAt": "",
    "createdAt": "2025-09-04 09:00",
    "lastLoginAt": "2026-12-27 10:00",
    "updatedAt": "2026-12-27 10:00"
}

// 当前登录账号对应的学生档案：token 为服务商演示账号时切换为陈同学
export let mockProfile = mockZhangProfile
function syncMockProfile() {
    mockProfile = currentMockAccount().key === 'merchant' ? mockChenProfile : mockZhangProfile
}

export const MOCK_GOODS = [
    {
        "id": "g1",
        "userId": "65a000000000000000000002",
        "title": "高等数学（第七版）教材",
        "description": "使用一学期，无涂画，封面完好。",
        "category": "TEXTBOOK",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 25,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "3号楼",
        "pickupPlace": "3号楼楼下",
        "images": [
            "/images/book-1.svg"
        ],
        "tags": [
            "教材",
            "考研"
        ],
        "sellerName": "李同学",
        "sellerCredit": 98,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g2",
        "userId": "65a000000000000000000003",
        "title": "iPad 10 代 + 手写笔",
        "description": "闲置出租，可当面测试，押金线下协商。",
        "category": "ELECTRONICS",
        "condition": "LIKE_NEW",
        "tradeMode": "RENT",
        "price": 0,
        "rent": 15,
        "rentUnit": "DAY",
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "12号楼",
        "pickupPlace": "12号楼楼下",
        "images": [
            "/images/digi-3.svg"
        ],
        "tags": [
            "平板",
            "学习"
        ],
        "sellerName": "王同学",
        "sellerCredit": 95,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g3",
        "userId": "65a000000000000000000004",
        "title": "羽毛球拍一对",
        "description": "拍框完好，想换一本英语词典或耳机。",
        "category": "SPORTS",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "EXCHANGE",
        "price": 0,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "英语词典或耳机",
        "campus": "HANGKONG",
        "building": "7号楼",
        "pickupPlace": "7号楼楼下",
        "images": [
            "/images/sport-1.svg"
        ],
        "tags": [
            "运动",
            "置换"
        ],
        "sellerName": "赵同学",
        "sellerCredit": 92,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g4",
        "userId": "65a000000000000000000005",
        "title": "台灯与收纳盒",
        "description": "毕业清宿舍，自提即可，免费赠送。",
        "category": "DAILY",
        "condition": "BRAND_NEW",
        "tradeMode": "DONATE",
        "price": 0,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "LONGQUAN",
        "building": "21号楼",
        "pickupPlace": "21号楼楼下",
        "images": [
            "/images/daily-1.svg"
        ],
        "tags": [
            "宿舍",
            "免费"
        ],
        "sellerName": "陈同学",
        "sellerCredit": 100,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g5",
        "userId": "65a000000000000000000006",
        "title": "牛津英语词典（第9版）",
        "description": "四六级复习可用，内页干净，无缺页。",
        "category": "TEXTBOOK",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 18,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "6号楼",
        "pickupPlace": "6号楼楼下",
        "images": [
            "/images/book-2.svg"
        ],
        "tags": [
            "英语",
            "词典"
        ],
        "sellerName": "孙同学",
        "sellerCredit": 97,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g6",
        "userId": "65a000000000000000000008",
        "title": "数据结构与算法分析（C语言版）",
        "description": "课后题写得不多，附赠手写笔记。",
        "category": "TEXTBOOK",
        "condition": "LIKE_NEW",
        "tradeMode": "SELL",
        "price": 22,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "5号楼",
        "pickupPlace": "5号楼楼下",
        "images": [
            "/images/book-2.svg"
        ],
        "tags": [
            "考研",
            "计算机"
        ],
        "sellerName": "刘同学",
        "sellerCredit": 96,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g7",
        "userId": "65a000000000000000000006",
        "title": "大学英语四级真题（听力册全新）",
        "description": "真题做过两套，答案解析完整。",
        "category": "TEXTBOOK",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 12,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "3号楼",
        "pickupPlace": "3号楼楼下",
        "images": [
            "/images/book-3.svg"
        ],
        "tags": [
            "四级",
            "英语"
        ],
        "sellerName": "孙同学",
        "sellerCredit": 94,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g8",
        "userId": "65a000000000000000000005",
        "title": "考研英语词汇红宝书",
        "description": "乱序版，几乎没有划线。",
        "category": "TEXTBOOK",
        "condition": "LIKE_NEW",
        "tradeMode": "SELL",
        "price": 18,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "9号楼",
        "pickupPlace": "9号楼楼下",
        "images": [
            "/images/book-1.svg"
        ],
        "tags": [
            "考研",
            "英语"
        ],
        "sellerName": "陈同学",
        "sellerCredit": 95,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g9",
        "userId": "65a000000000000000000003",
        "title": "机械键盘（87键茶轴）",
        "description": "自用一年，手感顺滑，键帽无打油。",
        "category": "ELECTRONICS",
        "condition": "LIKE_NEW",
        "tradeMode": "SELL",
        "price": 99,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "LONGQUAN",
        "building": "12号楼",
        "pickupPlace": "12号楼楼下",
        "images": [
            "/images/digi-4.svg"
        ],
        "tags": [
            "键盘",
            "宿舍"
        ],
        "sellerName": "王同学",
        "sellerCredit": 97,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g10",
        "userId": "65a000000000000000000007",
        "title": "索尼降噪耳机 WH-1000XM4",
        "description": "续航正常，耳罩有轻微使用痕迹，附收纳盒。",
        "category": "ELECTRONICS",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 420,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "3号楼",
        "pickupPlace": "3号楼楼下",
        "images": [
            "/images/digi-2.svg"
        ],
        "tags": [
            "耳机",
            "降噪"
        ],
        "sellerName": "周同学",
        "sellerCredit": 93,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g11",
        "userId": "65a000000000000000000004",
        "title": "小米手环 8（标准版）",
        "description": "全新未拆封，换手机送的。",
        "category": "ELECTRONICS",
        "condition": "BRAND_NEW",
        "tradeMode": "SELL",
        "price": 65,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "7号楼",
        "pickupPlace": "7号楼楼下",
        "images": [
            "/images/digi-5.svg"
        ],
        "tags": [
            "手环",
            "数码"
        ],
        "sellerName": "赵同学",
        "sellerCredit": 99,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g12",
        "userId": "65a000000000000000000005",
        "title": "罗技无线鼠标 M330",
        "description": "静音款，电池仓正常，附接收器。",
        "category": "ELECTRONICS",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 35,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "2号楼",
        "pickupPlace": "2号楼楼下",
        "images": [
            "/images/digi-6.svg"
        ],
        "tags": [
            "鼠标",
            "静音"
        ],
        "sellerName": "陈同学",
        "sellerCredit": 92,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g13",
        "userId": "65a000000000000000000006",
        "title": "联想小新笔记本散热支架",
        "description": "铝合金材质，可调高度，适合宿舍使用。",
        "category": "ELECTRONICS",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 25,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "4号楼",
        "pickupPlace": "4号楼楼下",
        "images": [
            "/images/digi-1.svg"
        ],
        "tags": [
            "电脑",
            "支架"
        ],
        "sellerName": "孙同学",
        "sellerCredit": 90,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g14",
        "userId": "65a000000000000000000008",
        "title": "拍立得相机 mini 11（可租）",
        "description": "含一盒相纸，租用需爱护，当面交接。",
        "category": "ELECTRONICS",
        "condition": "LIKE_NEW",
        "tradeMode": "RENT",
        "price": 0,
        "rent": 20,
        "rentUnit": "DAY",
        "deposit": 0,
        "exchangeFor": "",
        "campus": "LONGQUAN",
        "building": "11号楼",
        "pickupPlace": "11号楼楼下",
        "images": [
            "/images/digi-7.svg"
        ],
        "tags": [
            "相机",
            "摄影"
        ],
        "sellerName": "刘同学",
        "sellerCredit": 96,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g15",
        "userId": "65a000000000000000000009",
        "title": "迪卡侬瑜伽垫（加厚）",
        "description": "买重了，全新未拆。",
        "category": "SPORTS",
        "condition": "BRAND_NEW",
        "tradeMode": "SELL",
        "price": 30,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "15号楼",
        "pickupPlace": "15号楼楼下",
        "images": [
            "/images/sport-1.svg"
        ],
        "tags": [
            "瑜伽",
            "健身"
        ],
        "sellerName": "吴同学",
        "sellerCredit": 98,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g16",
        "userId": "65a000000000000000000008",
        "title": "捷安特通勤自行车（24寸）",
        "description": "有正常使用痕迹，刹车灵敏，附车锁。",
        "category": "SPORTS",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 260,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "6号楼",
        "pickupPlace": "6号楼楼下",
        "images": [
            "/images/sport-2.svg"
        ],
        "tags": [
            "自行车",
            "通勤"
        ],
        "sellerName": "刘同学",
        "sellerCredit": 94,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g17",
        "userId": "65a000000000000000000005",
        "title": "斯伯丁篮球（7号）",
        "description": "打了几次，气足，弹力正常。",
        "category": "SPORTS",
        "condition": "LIKE_NEW",
        "tradeMode": "SELL",
        "price": 45,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "21号楼",
        "pickupPlace": "21号楼楼下",
        "images": [
            "/images/sport-4.svg"
        ],
        "tags": [
            "篮球",
            "运动"
        ],
        "sellerName": "陈同学",
        "sellerCredit": 95,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g18",
        "userId": "65a000000000000000000007",
        "title": "哑铃一对（5kg）",
        "description": "家用练臂，自提，约好时间楼下见。",
        "category": "SPORTS",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 50,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "8号楼",
        "pickupPlace": "8号楼楼下",
        "images": [
            "/images/sport-6.svg"
        ],
        "tags": [
            "健身",
            "宿舍"
        ],
        "sellerName": "周同学",
        "sellerCredit": 91,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g19",
        "userId": "65a000000000000000000010",
        "title": "双翘滑板",
        "description": "板面有磨损，轮子顺滑。",
        "category": "SPORTS",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 80,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "LONGQUAN",
        "building": "2号楼",
        "pickupPlace": "2号楼楼下",
        "images": [
            "/images/sport-5.svg"
        ],
        "tags": [
            "滑板",
            "出行"
        ],
        "sellerName": "钱同学",
        "sellerCredit": 90,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g20",
        "userId": "65a000000000000000000006",
        "title": "宿舍小冰箱（46L）",
        "description": "冷冻冷藏都正常，自提优先。",
        "category": "DAILY",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 180,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "3号楼",
        "pickupPlace": "3号楼楼下",
        "images": [
            "/images/daily-7.svg"
        ],
        "tags": [
            "宿舍",
            "家电"
        ],
        "sellerName": "孙同学",
        "sellerCredit": 93,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g21",
        "userId": "65a000000000000000000002",
        "title": "可折叠书桌（60cm）",
        "description": "桌面有轻微划痕，结构稳固，可折叠。",
        "category": "DAILY",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 40,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "9号楼",
        "pickupPlace": "9号楼楼下",
        "images": [
            "/images/daily-3.svg"
        ],
        "tags": [
            "书桌",
            "宿舍"
        ],
        "sellerName": "李同学",
        "sellerCredit": 92,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g22",
        "userId": "65a000000000000000000004",
        "title": "加湿器（USB 小型）",
        "description": "雾量正常，换新出。",
        "category": "DAILY",
        "condition": "LIKE_NEW",
        "tradeMode": "SELL",
        "price": 45,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "12号楼",
        "pickupPlace": "12号楼楼下",
        "images": [
            "/images/daily-4.svg"
        ],
        "tags": [
            "加湿器",
            "宿舍"
        ],
        "sellerName": "赵同学",
        "sellerCredit": 95,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g23",
        "userId": "65a000000000000000000005",
        "title": "收纳箱三件套",
        "description": "全新未用，大中小三件套。",
        "category": "DAILY",
        "condition": "BRAND_NEW",
        "tradeMode": "SELL",
        "price": 20,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "3号楼",
        "pickupPlace": "3号楼楼下",
        "images": [
            "/images/daily-5.svg"
        ],
        "tags": [
            "收纳",
            "宿舍"
        ],
        "sellerName": "陈同学",
        "sellerCredit": 97,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g24",
        "userId": "65a000000000000000000007",
        "title": "二手电煮锅（1.5L）",
        "description": "煮面煮粥都行，已清洗。",
        "category": "DAILY",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 35,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "LONGQUAN",
        "building": "5号楼",
        "pickupPlace": "5号楼楼下",
        "images": [
            "/images/daily-6.svg"
        ],
        "tags": [
            "电煮锅",
            "厨房"
        ],
        "sellerName": "周同学",
        "sellerCredit": 90,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g25",
        "userId": "65a000000000000000000009",
        "title": "优衣库羽绒服（L码）",
        "description": "穿过两次，无破损，已洗。",
        "category": "BEAUTY",
        "condition": "LIKE_NEW",
        "tradeMode": "SELL",
        "price": 150,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "1号楼",
        "pickupPlace": "1号楼楼下",
        "images": [
            "/images/clothes-1.svg"
        ],
        "tags": [
            "羽绒服",
            "冬季"
        ],
        "sellerName": "吴同学",
        "sellerCredit": 94,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g26",
        "userId": "65a000000000000000000006",
        "title": "耐克运动鞋（42码）",
        "description": "鞋底轻微磨损，已清洗。",
        "category": "BEAUTY",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 180,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "8号楼",
        "pickupPlace": "8号楼楼下",
        "images": [
            "/images/clothes-2.svg"
        ],
        "tags": [
            "运动鞋",
            "42码"
        ],
        "sellerName": "孙同学",
        "sellerCredit": 92,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g27",
        "userId": "65a000000000000000000007",
        "title": "双肩书包（电脑包）",
        "description": "可放 15 寸电脑，拉链完好。",
        "category": "BEAUTY",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 45,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "4号楼",
        "pickupPlace": "4号楼楼下",
        "images": [
            "/images/clothes-3.svg"
        ],
        "tags": [
            "书包",
            "通勤"
        ],
        "sellerName": "周同学",
        "sellerCredit": 90,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g28",
        "userId": "65a000000000000000000008",
        "title": "冬季围巾帽子套装",
        "description": "全新，颜色偏深，适合送人。",
        "category": "BEAUTY",
        "condition": "BRAND_NEW",
        "tradeMode": "SELL",
        "price": 25,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "19号楼",
        "pickupPlace": "19号楼楼下",
        "images": [
            "/images/clothes-4.svg"
        ],
        "tags": [
            "围巾",
            "冬季"
        ],
        "sellerName": "刘同学",
        "sellerCredit": 96,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g29",
        "userId": "65a000000000000000000002",
        "title": "民谣吉他（38寸）",
        "description": "音准正常，附背带和变调夹。",
        "category": "FURNITURE",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 260,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "LONGQUAN",
        "building": "10号楼",
        "pickupPlace": "10号楼楼下",
        "images": [
            "/images/other-1.svg"
        ],
        "tags": [
            "吉他",
            "音乐"
        ],
        "sellerName": "李同学",
        "sellerCredit": 93,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g30",
        "userId": "65a000000000000000000004",
        "title": "毛绒小熊（全新）",
        "description": "夹娃娃夹到的，送给需要的同学，自提。",
        "category": "FURNITURE",
        "condition": "BRAND_NEW",
        "tradeMode": "DONATE",
        "price": 0,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "16号楼",
        "pickupPlace": "16号楼楼下",
        "images": [
            "/images/other-2.svg"
        ],
        "tags": [
            "玩偶",
            "赠送"
        ],
        "sellerName": "赵同学",
        "sellerCredit": 99,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g31",
        "userId": "65a000000000000000000005",
        "title": "多肉盆栽（含花盆）",
        "description": "好养活，每周浇一次水，自提。",
        "category": "FURNITURE",
        "condition": "BRAND_NEW",
        "tradeMode": "SELL",
        "price": 15,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "2号楼",
        "pickupPlace": "2号楼楼下",
        "images": [
            "/images/other-3.svg"
        ],
        "tags": [
            "绿植",
            "宿舍"
        ],
        "sellerName": "陈同学",
        "sellerCredit": 98,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g32",
        "userId": "65a000000000000000000006",
        "title": "露营帐篷（3-4人）",
        "description": "只露营过一次，防雨正常，附收纳袋。",
        "category": "FURNITURE",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 160,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "7号楼",
        "pickupPlace": "7号楼楼下",
        "images": [
            "/images/other-4.svg"
        ],
        "tags": [
            "露营",
            "户外"
        ],
        "sellerName": "孙同学",
        "sellerCredit": 94,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g33",
        "userId": "65a000000000000000000007",
        "title": "电子琴（88键）",
        "description": "含琴架，功能正常，需自提。",
        "category": "FURNITURE",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 300,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "10号楼",
        "pickupPlace": "10号楼楼下",
        "images": [
            "/images/other-5.svg"
        ],
        "tags": [
            "电子琴",
            "音乐"
        ],
        "sellerName": "周同学",
        "sellerCredit": 91,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "g34",
        "userId": "65a000000000000000000006",
        "title": "闲置教材置换：英语四级真题",
        "description": "想换一本六级真题或英语词典，可当面看。",
        "category": "TEXTBOOK",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "EXCHANGE",
        "price": 0,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "同价教材",
        "campus": "LONGQUAN",
        "building": "6号楼",
        "pickupPlace": "6号楼楼下",
        "images": [
            "/images/book-3.svg"
        ],
        "tags": [
            "四级",
            "置换"
        ],
        "sellerName": "孙同学",
        "sellerCredit": 97,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    }
]

export const mockMyGoods = [
    {
        "id": "m1",
        "userId": "65a000000000000000000001",
        "title": "高等数学（第七版）教材",
        "description": "自用教材，笔记工整，附赠习题册。",
        "category": "TEXTBOOK",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 25,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "3号楼",
        "pickupPlace": "3号楼下",
        "images": [
            "/images/book-1.svg"
        ],
        "tags": [
            "教材",
            "考研"
        ],
        "sellerName": "张同学",
        "sellerCredit": 100,
        "school": "成都信息工程大学",
        "status": "ON_SALE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-20",
        "updatedAt": "2026-12-20"
    },
    {
        "id": "m2",
        "userId": "65a000000000000000000001",
        "title": "旧台灯",
        "description": "灯罩完好，底座轻微掉漆，不嫌弃就拿走。",
        "category": "DAILY",
        "condition": "WELL_USED",
        "tradeMode": "DONATE",
        "price": 0,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "3号楼",
        "pickupPlace": "3号楼下",
        "images": [
            "/images/daily-1.svg"
        ],
        "tags": [
            "台灯",
            "赠品"
        ],
        "sellerName": "张同学",
        "sellerCredit": 100,
        "school": "成都信息工程大学",
        "status": "OFFLINE",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-15",
        "updatedAt": "2026-12-15"
    },
    {
        "id": "m3",
        "userId": "65a000000000000000000001",
        "title": "四级真题（已售出）",
        "description": "听力册全新，已转让给学妹。",
        "category": "TEXTBOOK",
        "condition": "SLIGHT_WEAR",
        "tradeMode": "SELL",
        "price": 15,
        "rent": null,
        "rentUnit": null,
        "deposit": 0,
        "exchangeFor": "",
        "campus": "HANGKONG",
        "building": "3号楼",
        "pickupPlace": "3号楼下",
        "images": [
            "/images/book-3.svg"
        ],
        "tags": [
            "四级",
            "真题"
        ],
        "sellerName": "张同学",
        "sellerCredit": 100,
        "school": "成都信息工程大学",
        "status": "COMPLETED",
        "auditRemark": "",
        "auditedBy": "",
        "auditedAt": "",
        "viewCount": 0,
        "collectCount": 0,
        "createdAt": "2026-12-10",
        "updatedAt": "2026-12-10"
    }
]

export const mockAppoints = [
    {
        "id": "a1",
        "fromUserId": "65a000000000000000000001",
        "toUserId": "65a000000000000000000003",
        "goodsId": "g2",
        "targetSnapshot": {
            "title": "iPad 10 代 + 手写笔",
            "cover": "/images/digi-3.svg",
            "price": null,
            "rent": 15,
            "rentUnit": "DAY",
            "deposit": 0
        },
        "tradeMode": "RENT",
        "appointTime": "2026-12-28 18:00",
        "originalAppointTime": "",
        "pickupPlace": "12号楼楼下",
        "remark": "租三天，想先试机",
        "status": "CONFIRMED",
        "stage": "HANDOVER",
        "fromConfirmed": true,
        "toConfirmed": true,
        "cancelReason": "",
        "fulfilledAt": "",
        "createdAt": "2026-12-26",
        "updatedAt": "2026-12-27",
        "other": "王同学",
        "goodsTitle": "iPad 10 代 + 手写笔",
        "isService": false
    },
    {
        "id": "a2",
        "fromUserId": "65a000000000000000000002",
        "toUserId": "65a000000000000000000001",
        "goodsId": "m1",
        "targetSnapshot": {
            "title": "高等数学（第七版）教材",
            "cover": "/images/book-1.svg",
            "price": 25,
            "rent": null,
            "rentUnit": "",
            "deposit": 0
        },
        "tradeMode": "SELL",
        "appointTime": "2026-12-29 12:00",
        "originalAppointTime": "",
        "pickupPlace": "3号楼楼下",
        "remark": "下午下课后来拿",
        "status": "PENDING",
        "stage": null,
        "fromConfirmed": false,
        "toConfirmed": false,
        "cancelReason": "",
        "fulfilledAt": "",
        "createdAt": "2026-12-27",
        "updatedAt": "2026-12-27",
        "other": "李同学",
        "goodsTitle": "高等数学（第七版）教材",
        "isService": false
    },
    {
        "id": "a3",
        "fromUserId": "65a000000000000000000001",
        "toUserId": "65a000000000000000000004",
        "goodsId": "g3",
        "targetSnapshot": {
            "title": "羽毛球拍一对",
            "cover": "/images/sport-1.svg",
            "price": null,
            "rent": null,
            "rentUnit": "",
            "deposit": 0
        },
        "tradeMode": "EXCHANGE",
        "appointTime": "2026-12-24 16:00",
        "originalAppointTime": "",
        "pickupPlace": "7号楼楼下",
        "remark": "约好带英语词典来换",
        "status": "COMPLETED",
        "stage": null,
        "fromConfirmed": true,
        "toConfirmed": true,
        "cancelReason": "",
        "fulfilledAt": "2026-12-25",
        "createdAt": "2026-12-22",
        "updatedAt": "2026-12-25",
        "other": "赵同学",
        "goodsTitle": "羽毛球拍一对",
        "isService": false
    }
]

export const mockCollects = [
    {
        "id": "c1",
        "userId": "65a000000000000000000001",
        "goodsId": "g2",
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-26",
        "title": "iPad 10 代 + 手写笔",
        "price": "出租 ¥15/天"
    },
    {
        "id": "c2",
        "userId": "65a000000000000000000001",
        "goodsId": "g4",
        "school": "成都信息工程大学",
        "campus": "LONGQUAN",
        "createdAt": "2026-12-26",
        "title": "台灯与收纳盒",
        "price": "赠送"
    },
    {
        "id": "c3",
        "userId": "65a000000000000000000001",
        "goodsId": "g10",
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-25",
        "title": "索尼降噪耳机 WH-1000XM4",
        "price": "¥420"
    },
    {
        "id": "c4",
        "userId": "65a000000000000000000001",
        "goodsId": "g16",
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-24",
        "title": "捷安特通勤自行车（24寸）",
        "price": "¥260"
    }
]

export const mockMessages = [
    {
        "id": "n1",
        "userId": "65a000000000000000000001",
        "type": "APPOINT",
        "title": "预约通知",
        "content": "李同学预约了你的《高等数学（第七版）教材》",
        "bizType": "APPOINT",
        "bizId": "a2",
        "read": false,
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-27 10:20"
    },
    {
        "id": "n2",
        "userId": "65a000000000000000000001",
        "type": "MATCH",
        "title": "求购撮合",
        "content": "你的求购「英语词典」匹配到 1 件在售闲置：牛津英语词典（第9版）",
        "bizType": "WANT_BUY",
        "bizId": "w1",
        "read": false,
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-26 15:00"
    },
    {
        "id": "n3",
        "userId": "65a000000000000000000001",
        "type": "EVALUATE",
        "title": "评价提醒",
        "content": "赵同学给你评价了 5 星",
        "bizType": "EVALUATE",
        "bizId": "a3",
        "read": true,
        "school": "成都信息工程大学",
        "campus": "LONGQUAN",
        "createdAt": "2026-12-24 17:30"
    },
    {
        "id": "n4",
        "userId": "65a000000000000000000001",
        "type": "SYSTEM",
        "title": "系统通知",
        "content": "你发布的「高等数学（第七版）教材」已通过审核，正在闲置广场展示",
        "bizType": "GOODS",
        "bizId": "m1",
        "read": true,
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-26 09:10"
    },
    {
        "id": "n5",
        "userId": "65a000000000000000000001",
        "type": "APPOINT",
        "title": "预约通知",
        "content": "你的服务预约「大件搬运」已被商家确认，记得按时到场",
        "bizType": "APPOINT",
        "bizId": "sa2",
        "read": false,
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-25 18:40"
    },
    {
        "id": "n6",
        "userId": "65a000000000000000000001",
        "type": "MATCH",
        "title": "求购撮合",
        "content": "你的求购「机械键盘」匹配到 1 件在售闲置：机械键盘（87键茶轴）",
        "bizType": "GOODS",
        "bizId": "g9",
        "read": false,
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-26 16:20"
    },
    {
        "id": "n7",
        "userId": "65a000000000000000000011",
        "type": "APPOINT",
        "title": "预约通知",
        "content": "王同学预约了你的「大件搬运」服务，请及时确认",
        "bizType": "APPOINT",
        "bizId": "sa1",
        "read": false,
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-27 11:05"
    },
    {
        "id": "n8",
        "userId": "65a000000000000000000011",
        "type": "EVALUATE",
        "title": "评价提醒",
        "content": "你收到了新的服务评价，可前往「评价回复」查看并回复",
        "bizType": "",
        "bizId": "",
        "read": false,
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-26 18:30"
    }
]

export const mockChats = {
    "65a000000000000000000001_65a000000000000000000003": [
        {
            "id": "t10",
            "sessionId": "65a000000000000000000001_65a000000000000000000003",
            "participants": [
                "65a000000000000000000001",
                "65a000000000000000000003"
            ],
            "senderId": "65a000000000000000000001",
            "receiverId": "65a000000000000000000003",
            "content": "是茶轴的吗？",
            "msgType": "TEXT",
            "read": true,
            "school": "成都信息工程大学",
            "campus": "HANGKONG",
            "createdAt": "2026-12-27 09:30"
        },
        {
            "id": "t11",
            "sessionId": "65a000000000000000000001_65a000000000000000000003",
            "participants": [
                "65a000000000000000000003",
                "65a000000000000000000001"
            ],
            "senderId": "65a000000000000000000003",
            "receiverId": "65a000000000000000000001",
            "content": "是的，可以来宿舍试",
            "msgType": "TEXT",
            "read": true,
            "school": "成都信息工程大学",
            "campus": "LONGQUAN",
            "createdAt": "2026-12-27 09:42"
        },
        {
            "id": "t1",
            "sessionId": "65a000000000000000000001_65a000000000000000000003",
            "participants": [
                "65a000000000000000000001",
                "65a000000000000000000003"
            ],
            "senderId": "65a000000000000000000001",
            "receiverId": "65a000000000000000000003",
            "content": "你好，明天下午方便当面测试吗？",
            "msgType": "TEXT",
            "read": true,
            "school": "成都信息工程大学",
            "campus": "HANGKONG",
            "createdAt": "2026-12-27 10:12"
        },
        {
            "id": "t2",
            "sessionId": "65a000000000000000000001_65a000000000000000000003",
            "participants": [
                "65a000000000000000000003",
                "65a000000000000000000001"
            ],
            "senderId": "65a000000000000000000003",
            "receiverId": "65a000000000000000000001",
            "content": "可以的，12号楼下见",
            "msgType": "TEXT",
            "read": true,
            "school": "成都信息工程大学",
            "campus": "HANGKONG",
            "createdAt": "2026-12-27 10:15"
        }
    ],
    "65a000000000000000000001_65a000000000000000000002": [
        {
            "id": "t3",
            "sessionId": "65a000000000000000000001_65a000000000000000000002",
            "participants": [
                "65a000000000000000000001",
                "65a000000000000000000002"
            ],
            "senderId": "65a000000000000000000001",
            "receiverId": "65a000000000000000000002",
            "content": "你好，这本书还在吗？",
            "msgType": "TEXT",
            "read": false,
            "school": "成都信息工程大学",
            "campus": "HANGKONG",
            "createdAt": "2026-12-26 16:00"
        },
        {
            "id": "t4",
            "sessionId": "65a000000000000000000001_65a000000000000000000002",
            "participants": [
                "65a000000000000000000002",
                "65a000000000000000000001"
            ],
            "senderId": "65a000000000000000000002",
            "receiverId": "65a000000000000000000001",
            "content": "在的，可以约时间自提",
            "msgType": "TEXT",
            "read": true,
            "school": "成都信息工程大学",
            "campus": "HANGKONG",
            "createdAt": "2026-12-26 16:05"
        },
        {
            "id": "t5",
            "sessionId": "65a000000000000000000001_65a000000000000000000002",
            "participants": [
                "65a000000000000000000002",
                "65a000000000000000000001"
            ],
            "senderId": "65a000000000000000000002",
            "receiverId": "65a000000000000000000001",
            "content": "你好，这本书还在吗？",
            "msgType": "TEXT",
            "read": false,
            "school": "成都信息工程大学",
            "campus": "LONGQUAN",
            "createdAt": "2026-12-27 10:18"
        },
        {
            "id": "t6",
            "sessionId": "65a000000000000000000001_65a000000000000000000002",
            "participants": [
                "65a000000000000000000001",
                "65a000000000000000000002"
            ],
            "senderId": "65a000000000000000000001",
            "receiverId": "65a000000000000000000002",
            "content": "在的，3号楼下方便自提",
            "msgType": "TEXT",
            "read": true,
            "school": "成都信息工程大学",
            "campus": "HANGKONG",
            "createdAt": "2026-12-27 10:24"
        }
    ],
    "65a000000000000000000001_65a000000000000000000004": [
        {
            "id": "t7",
            "sessionId": "65a000000000000000000001_65a000000000000000000004",
            "participants": [
                "65a000000000000000000001",
                "65a000000000000000000004"
            ],
            "senderId": "65a000000000000000000001",
            "receiverId": "65a000000000000000000004",
            "content": "球拍还在吗？可以置换",
            "msgType": "TEXT",
            "read": true,
            "school": "成都信息工程大学",
            "campus": "HANGKONG",
            "createdAt": "2026-12-26 15:10"
        },
        {
            "id": "t8",
            "sessionId": "65a000000000000000000001_65a000000000000000000004",
            "participants": [
                "65a000000000000000000004",
                "65a000000000000000000001"
            ],
            "senderId": "65a000000000000000000004",
            "receiverId": "65a000000000000000000001",
            "content": "在的，想换点什么？",
            "msgType": "TEXT",
            "read": true,
            "school": "成都信息工程大学",
            "campus": "HANGKONG",
            "createdAt": "2026-12-26 15:18"
        }
    ],
    "65a000000000000000000001_65a000000000000000000006": [
        {
            "id": "t9",
            "sessionId": "65a000000000000000000001_65a000000000000000000006",
            "participants": [
                "65a000000000000000000006",
                "65a000000000000000000001"
            ],
            "senderId": "65a000000000000000000006",
            "receiverId": "65a000000000000000000001",
            "content": "词典有的，可以小刀",
            "msgType": "TEXT",
            "read": false,
            "school": "成都信息工程大学",
            "campus": "HANGKONG",
            "createdAt": "2026-12-26 15:00"
        }
    ]
}

export const mockChatSessions = {
    "65a000000000000000000001_65a000000000000000000003": {
        "sellerName": "王同学",
        "sellerId": "65a000000000000000000003",
        "goodsId": "g2",
        "goodsTitle": "iPad 10 代 + 手写笔",
        "appointId": "a1"
    },
    "65a000000000000000000001_65a000000000000000000002": {
        "sellerName": "李同学",
        "sellerId": "65a000000000000000000002",
        "goodsId": "m1",
        "goodsTitle": "高等数学（第七版）教材",
        "appointId": "a2"
    },
    "65a000000000000000000001_65a000000000000000000004": {
        "sellerName": "赵同学",
        "sellerId": "65a000000000000000000004",
        "goodsId": "g3",
        "goodsTitle": "羽毛球拍一对",
        "appointId": "a3"
    },
    "65a000000000000000000001_65a000000000000000000006": {
        "sellerName": "孙同学",
        "sellerId": "65a000000000000000000006",
        "goodsId": "g5",
        "goodsTitle": "牛津英语词典（第9版）",
        "appointId": ""
    }
}

export const mockWantBuys = [
    {
        "id": "w1",
        "userId": "65a000000000000000000001",
        "description": "无缺页即可，接受轻微使用痕迹",
        "keywords": [
            "英语词典"
        ],
        "category": "TEXTBOOK",
        "campus": "LONGQUAN",
        "school": "成都信息工程大学",
        "expectPrice": 30,
        "status": "MATCHED",
        "matchedGoodsId": "g5",
        "matchedAt": "2026-12-26",
        "createdAt": "2026-12-26",
        "updatedAt": "2026-12-26",
        "closedAt": "",
        "ownerName": "张同学"
    },
    {
        "id": "w2",
        "userId": "65a000000000000000000002",
        "description": "通勤用，能骑就行，最好带车锁",
        "keywords": [
            "自行车"
        ],
        "category": "SPORTS",
        "campus": "HANGKONG",
        "school": "成都信息工程大学",
        "expectPrice": 200,
        "status": "MATCHED",
        "matchedGoodsId": "g16",
        "matchedAt": "2026-12-25",
        "createdAt": "2026-12-25",
        "updatedAt": "2026-12-25",
        "closedAt": "",
        "ownerName": "李同学"
    },
    {
        "id": "w3",
        "userId": "65a000000000000000000002",
        "description": "茶轴优先，宿舍用静音更好",
        "keywords": [
            "机械键盘"
        ],
        "category": "ELECTRONICS",
        "campus": "HANGKONG",
        "school": "成都信息工程大学",
        "expectPrice": 100,
        "status": "MATCHED",
        "matchedGoodsId": "g9",
        "matchedAt": "2026-12-26",
        "createdAt": "2026-12-26",
        "updatedAt": "2026-12-26",
        "closedAt": "",
        "ownerName": "李同学"
    },
    {
        "id": "w4",
        "userId": "65a000000000000000000002",
        "description": "数学英语都可以，有笔记更好",
        "keywords": [
            "考研资料"
        ],
        "category": "TEXTBOOK",
        "campus": "HANGKONG",
        "school": "成都信息工程大学",
        "expectPrice": 30,
        "status": "CLOSED",
        "matchedGoodsId": "",
        "matchedAt": "",
        "createdAt": "2026-12-18",
        "updatedAt": "2026-12-20",
        "closedAt": "2026-12-20",
        "ownerName": "李同学"
    }
]

export const mockBehaviors = [
    {
        "id": "bh1",
        "userId": "65a000000000000000000001",
        "goodsId": "g1",
        "type": "VIEW",
        "category": "TEXTBOOK",
        "refId": "",
        "day": "2026-12-26",
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-26"
    },
    {
        "id": "bh2",
        "userId": "65a000000000000000000001",
        "goodsId": "g2",
        "type": "COLLECT",
        "category": "ELECTRONICS",
        "refId": "",
        "day": "2026-12-26",
        "school": "成都信息工程大学",
        "campus": "LONGQUAN",
        "createdAt": "2026-12-26"
    }
]

export const mockSellerEvaluates = []

export const mockSellerReviews = [
    {
        "id": "sr-u1",
        "appointId": "a2",
        "fromUserId": "65a000000000000000000004",
        "toUserId": "65a000000000000000000002",
        "goodsId": "",
        "serviceId": "",
        "merchantId": "",
        "score": 5,
        "content": "发货准时，教材保存得很好",
        "images": [],
        "reply": "",
        "replyAt": "",
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "sellerName": "李同学"
    },
    {
        "id": "sr-u2",
        "appointId": "",
        "fromUserId": "65a000000000000000000005",
        "toUserId": "65a000000000000000000003",
        "goodsId": "",
        "serviceId": "",
        "merchantId": "",
        "score": 5,
        "content": "平板当面验机，沟通顺畅",
        "images": [],
        "reply": "",
        "replyAt": "",
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "sellerName": "王同学"
    },
    {
        "id": "sr-u3",
        "appointId": "a3",
        "fromUserId": "65a000000000000000000001",
        "toUserId": "65a000000000000000000004",
        "goodsId": "",
        "serviceId": "",
        "merchantId": "",
        "score": 4,
        "content": "球拍成色不错，交付顺利",
        "images": [],
        "reply": "",
        "replyAt": "",
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "sellerName": "赵同学"
    },
    {
        "id": "sr-u4",
        "appointId": "",
        "fromUserId": "65a000000000000000000006",
        "toUserId": "65a000000000000000000007",
        "goodsId": "",
        "serviceId": "",
        "merchantId": "",
        "score": 5,
        "content": "耳机和描述一致，还附了收纳盒",
        "images": [],
        "reply": "",
        "replyAt": "",
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "sellerName": "周同学"
    },
    {
        "id": "sr-u5",
        "appointId": "",
        "fromUserId": "65a000000000000000000007",
        "toUserId": "65a000000000000000000008",
        "goodsId": "",
        "serviceId": "",
        "merchantId": "",
        "score": 4,
        "content": "自行车好骑，交易很爽快",
        "images": [],
        "reply": "",
        "replyAt": "",
        "school": "成都信息工程大学",
        "campus": "LONGQUAN",
        "sellerName": "刘同学"
    }
]

export const mockEvaluates = []

export const mockFulfillments = {}

export const mockMerchants = [
    {
        "id": "me1",
        "userId": "65a000000000000000000011",
        "name": "拾序搬运队",
        "contact": "13800000002",
        "licenseImage": "/images/qual-1.svg",
        "serviceScope": "大件搬运、旧物回收",
        "description": "校内搬家、大件代搬与旧物回收，服务及时",
        "campus": "HANGKONG",
        "school": "成都信息工程大学",
        "status": "APPROVED",
        "adminRemark": "",
        "reviewedBy": "65a000000000000000000099",
        "reviewedAt": "2026-12-11",
        "avgScore": 4.9,
        "evaluateCount": 8,
        "createdAt": "2026-12-10 09:00",
        "updatedAt": "2026-12-11 10:00"
    },
    {
        "id": "me2",
        "userId": "65a000000000000000000012",
        "name": "校园快修",
        "contact": "13800000003",
        "licenseImage": "/images/qual-2.svg",
        "serviceScope": "手机维修",
        "description": "手机换屏、电池更换，校内上门",
        "campus": "HANGKONG",
        "school": "成都信息工程大学",
        "status": "PENDING",
        "adminRemark": "",
        "reviewedBy": "",
        "reviewedAt": "",
        "avgScore": 0,
        "evaluateCount": 0,
        "createdAt": "2026-12-26 14:00",
        "updatedAt": "2026-12-26 14:00"
    }
]

export const mockMyMerchant = {
    "id": "",
    "userId": "65a000000000000000000001",
    "name": "",
    "contact": "",
    "licenseImage": "",
    "serviceScope": "",
    "description": "",
    "campus": "HANGKONG",
    "school": "成都信息工程大学",
    "status": "NONE",
    "adminRemark": "",
    "reviewedBy": "",
    "reviewedAt": "",
    "avgScore": 0,
    "evaluateCount": 0,
    "createdAt": "",
    "updatedAt": ""
}

export const mockServices = [
    {
        "id": "s1",
        "merchantId": "me1",
        "category": "MOVING",
        "name": "大件搬运",
        "description": "宿舍楼至校门口，含搬运费",
        "price": 30,
        "location": "航空港校区各宿舍楼下",
        "campus": "HANGKONG",
        "school": "成都信息工程大学",
        "status": "ON",
        "forcedOff": false,
        "offlineReason": "",
        "createdAt": "2026-12-10",
        "updatedAt": "2026-12-10"
    },
    {
        "id": "s2",
        "merchantId": "me1",
        "category": "CLEANING",
        "name": "衣物清洗",
        "description": "冬被、羽绒服清洗",
        "price": 20,
        "location": "航空港校区生活区",
        "campus": "LONGQUAN",
        "school": "成都信息工程大学",
        "status": "ON",
        "forcedOff": false,
        "offlineReason": "",
        "createdAt": "2026-12-12",
        "updatedAt": "2026-12-12"
    },
    {
        "id": "s3",
        "merchantId": "me1",
        "category": "RECYCLE",
        "name": "旧物回收",
        "description": "毕业生旧物上门回收",
        "price": 30,
        "location": "航空港校区",
        "campus": "HANGKONG",
        "school": "成都信息工程大学",
        "status": "OFF",
        "forcedOff": false,
        "offlineReason": "",
        "createdAt": "2026-12-15",
        "updatedAt": "2026-12-15"
    }
]

export const mockServiceAppoints = [
    {
        "id": "sa1",
        "fromUserId": "65a000000000000000000003",
        "toUserId": "65a000000000000000000011",
        "goodsId": "",
        "serviceId": "s1",
        "merchantId": "me1",
        "targetSnapshot": {
            "title": "大件搬运",
            "cover": "",
            "price": 30,
            "rent": null,
            "rentUnit": null,
            "deposit": 0
        },
        "tradeMode": "SERVICE",
        "appointTime": "2026-12-28 15:00",
        "originalAppointTime": "",
        "pickupPlace": "3号楼楼下",
        "remark": "一个衣柜和两箱书",
        "status": "PENDING",
        "stage": null,
        "cancelReason": "",
        "fulfilledAt": "",
        "createdAt": "2026-12-24",
        "updatedAt": "2026-12-24",
        "kind": "service",
        "isService": true,
        "serviceName": "大件搬运",
        "merchantName": "拾序搬运队",
        "other": "拾序搬运队",
        "studentName": "王同学",
        "reply": ""
    },
    {
        "id": "sa2",
        "fromUserId": "65a000000000000000000001",
        "toUserId": "65a000000000000000000011",
        "goodsId": "",
        "serviceId": "s2",
        "merchantId": "me1",
        "targetSnapshot": {
            "title": "衣物清洗",
            "cover": "",
            "price": 20,
            "rent": null,
            "rentUnit": null,
            "deposit": 0
        },
        "tradeMode": "SERVICE",
        "appointTime": "2026-12-27 17:00",
        "originalAppointTime": "",
        "pickupPlace": "12号楼楼下",
        "remark": "两件羽绒服",
        "status": "CONFIRMED",
        "stage": null,
        "cancelReason": "",
        "fulfilledAt": "",
        "createdAt": "2026-12-25",
        "updatedAt": "2026-12-25",
        "kind": "service",
        "isService": true,
        "serviceName": "衣物清洗",
        "merchantName": "拾序搬运队",
        "other": "拾序搬运队",
        "studentName": "张同学",
        "reply": ""
    },
    {
        "id": "sa3",
        "fromUserId": "65a000000000000000000003",
        "toUserId": "65a000000000000000000011",
        "goodsId": "",
        "serviceId": "s1",
        "merchantId": "me1",
        "targetSnapshot": {
            "title": "大件搬运",
            "cover": "",
            "price": 30,
            "rent": null,
            "rentUnit": null,
            "deposit": 0
        },
        "tradeMode": "SERVICE",
        "appointTime": "2026-12-24 10:00",
        "originalAppointTime": "",
        "pickupPlace": "7号楼楼下",
        "remark": "一张书桌",
        "status": "COMPLETED",
        "stage": null,
        "cancelReason": "",
        "fulfilledAt": "2026-12-25",
        "createdAt": "2026-12-22",
        "updatedAt": "2026-12-25",
        "kind": "service",
        "isService": true,
        "serviceName": "大件搬运",
        "merchantName": "拾序搬运队",
        "other": "拾序搬运队",
        "studentName": "赵同学",
        "reply": ""
    },
    {
        "id": "sa4",
        "fromUserId": "65a000000000000000000004",
        "toUserId": "65a000000000000000000011",
        "goodsId": "",
        "serviceId": "s2",
        "merchantId": "me1",
        "targetSnapshot": {
            "title": "衣物清洗",
            "cover": "",
            "price": 20,
            "rent": null,
            "rentUnit": null,
            "deposit": 0
        },
        "tradeMode": "SERVICE",
        "appointTime": "2026-12-23 14:00",
        "originalAppointTime": "",
        "pickupPlace": "5号楼楼下",
        "remark": "床上四件套",
        "status": "COMPLETED",
        "stage": null,
        "cancelReason": "",
        "fulfilledAt": "2026-12-23",
        "createdAt": "2026-12-21",
        "updatedAt": "2026-12-23",
        "kind": "service",
        "isService": true,
        "serviceName": "衣物清洗",
        "merchantName": "拾序搬运队",
        "other": "拾序搬运队",
        "studentName": "赵同学",
        "reply": ""
    }
]

export const mockServiceEvaluates = []

export const mockServiceReviews = [
    {
        "id": "sr1",
        "appointId": "sa3",
        "fromUserId": "65a000000000000000000003",
        "toUserId": "65a000000000000000000011",
        "goodsId": "",
        "serviceId": "s1",
        "merchantId": "me1",
        "score": 5,
        "content": "师傅准时，搬得很仔细",
        "images": [],
        "reply": "",
        "replyAt": "",
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-24 11:30",
        "studentName": "赵同学",
        "serviceName": "大件搬运"
    },
    {
        "id": "sr2",
        "appointId": "sa4",
        "fromUserId": "65a000000000000000000004",
        "toUserId": "65a000000000000000000011",
        "goodsId": "",
        "serviceId": "s2",
        "merchantId": "me1",
        "score": 4,
        "content": "洗得很干净，取件稍晚",
        "images": [],
        "reply": "",
        "replyAt": "",
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-22 16:00",
        "studentName": "赵同学",
        "serviceName": "衣物清洗"
    }
]

export const mockLoginLogs = [
    {
        "id": "lg1",
        "userId": "65a000000000000000000001",
        "phone": "138****0001",
        "success": true,
        "failReason": "",
        "ip": "10.12.3.21",
        "userAgent": "Chrome / Windows",
        "createdAt": "2026-12-27 09:05"
    },
    {
        "id": "lg2",
        "userId": "65a000000000000000000002",
        "phone": "138****0002",
        "success": false,
        "failReason": "LOGIN_FAILED",
        "ip": "10.12.3.45",
        "userAgent": "Edge / Windows",
        "createdAt": "2026-12-27 08:58"
    },
    {
        "id": "lg3",
        "userId": "65a000000000000000000001",
        "phone": "138****0001",
        "success": true,
        "failReason": "",
        "ip": "10.12.3.21",
        "userAgent": "Safari / iOS",
        "createdAt": "2026-12-26 21:30"
    }
]

export const mockBackups = [
    {
        "id": "bk1",
        "createdAt": "2026-12-26 03:00",
        "operator": "65a000000000000000000099",
        "collections": "user、goods、appoint、evaluate、chat_record 等集合",
        "size": "12.6 MB",
        "status": "SUCCESS"
    }
]

export const mockReports = [
    {
        "id": "r1",
        "reporterId": "65a000000000000000000001",
        "targetType": "GOODS",
        "targetId": "g1",
        "targetOwnerId": "65a000000000000000000002",
        "targetSnapshot": {
            "title": "高等数学（第七版）教材",
            "excerpt": "使用一学期，无涂画，封面完好。",
            "image": "/images/book-1.svg"
        },
        "category": "FAKE",
        "description": "疑似虚假信息",
        "evidenceImages": [],
        "status": "PENDING",
        "handlerId": "",
        "handleResult": "",
        "punishAction": "NONE",
        "handledAt": "",
        "school": "成都信息工程大学",
        "campus": "HANGKONG",
        "createdAt": "2026-12-27 09:00",
        "reporter": "张同学",
        "targetTitle": "高等数学（第七版）教材"
    }
]

export const mockNotices = [
    {
        "id": "no1",
        "title": "毕业季闲置流转倡议",
        "content": "请勿发布违规电器与管制物品。",
        "status": "PUBLISHED",
        "publisherId": "65a000000000000000000099",
        "withdrawnBy": "",
        "withdrawnAt": "",
        "createdAt": "2026-12-20"
    }
]

export const mockAdminUsers = [
    {
        "id": "65a000000000000000000001",
        "nickname": "张同学",
        "phone": "138****0001",
        "studentNo": "2024010101",
        "college": "计算机学院",
        "campus": "HANGKONG",
        "building": "3号楼",
        "contact": "13800000001",
        "realName": "张小明",
        "realNameStatus": "APPROVED",
        "realNameRejectReason": "",
        "role": "STUDENT",
        "creditScore": 100,
        "status": "NORMAL",
        "statusReason": "",
        "statusUpdatedBy": "",
        "statusUpdatedAt": "",
        "createdAt": "2025-09-01"
    },
    {
        "id": "65a000000000000000000002",
        "nickname": "李同学",
        "phone": "138****0002",
        "studentNo": "2024010102",
        "college": "外国语学院",
        "campus": "LONGQUAN",
        "building": "5号楼",
        "contact": "13800000002",
        "realName": "李小雨",
        "realNameStatus": "PENDING",
        "realNameRejectReason": "",
        "role": "STUDENT",
        "creditScore": 96,
        "status": "NORMAL",
        "statusReason": "",
        "statusUpdatedBy": "",
        "statusUpdatedAt": "",
        "createdAt": "2025-09-02"
    },
    {
        "id": "65a000000000000000000003",
        "nickname": "王同学",
        "phone": "138****0003",
        "studentNo": "2024010103",
        "college": "经济管理学院",
        "campus": "HANGKONG",
        "building": "7号楼",
        "contact": "13800000003",
        "realName": "王大力",
        "realNameStatus": "APPROVED",
        "realNameRejectReason": "",
        "role": "STUDENT",
        "creditScore": 88,
        "status": "LIMITED",
        "statusReason": "发布违禁电器，限制发布 7 天",
        "statusUpdatedBy": "65a000000000000000000099",
        "statusUpdatedAt": "2026-12-20 10:00",
        "createdAt": "2025-09-03"
    },
    {
        "id": "65a000000000000000000011",
        "nickname": "陈同学",
        "phone": "138****0002",
        "studentNo": "2024010104",
        "college": "计算机学院",
        "campus": "HANGKONG",
        "building": "6号楼",
        "contact": "13800000002",
        "realName": "陈明",
        "realNameStatus": "APPROVED",
        "realNameRejectReason": "",
        "role": "MERCHANT",
        "creditScore": 100,
        "status": "NORMAL",
        "statusReason": "",
        "statusUpdatedBy": "",
        "statusUpdatedAt": "",
        "createdAt": "2025-09-04"
    }
]

export const mockAuditGoods = [
    {
        "id": "ag1",
        "title": "宿舍小台灯",
        "category": "DAILY",
        "sellerName": "张同学",
        "status": "PENDING",
        "auditRemark": "",
        "createdAt": "2026-12-27 10:00"
    },
    {
        "id": "ag2",
        "title": "热得快（疑似违规电器）",
        "category": "DAILY",
        "sellerName": "李同学",
        "status": "PENDING",
        "auditRemark": "",
        "createdAt": "2026-12-27 10:10"
    }
]

export const mockAdminLogs = [
    {
        "id": "l1",
        "adminId": "65a000000000000000000099",
        "action": "AUDIT_REALNAME",
        "targetType": "USER",
        "targetId": "65a000000000000000000001",
        "detail": "通过张同学的实名认证",
        "createdAt": "2026-12-27 10:20"
    },
    {
        "id": "l2",
        "adminId": "65a000000000000000000099",
        "action": "HANDLE_REPORT",
        "targetType": "REPORT",
        "targetId": "r1",
        "detail": "举报经核实信息属实，已处理",
        "createdAt": "2026-12-27 09:00"
    },
    {
        "id": "l3",
        "adminId": "65a000000000000000000099",
        "action": "REFRESH_CACHE",
        "detail": "清理首页推荐与分类缓存",
        "createdAt": "2026-12-26 16:30"
    }
]

// ------------------------------------------------------------
// 供 api/user.js 调用的假逻辑
// ------------------------------------------------------------
export function mockLogin(data) {
    const account = data.phone || data.email || data.account
    const matched = MOCK_ACCOUNTS.find(a => a.phone === account || a.email === account)
    if (!matched || data.password !== matched.password) {
        return Promise.reject(new Error('手机号/邮箱或密码错误'))
    }
    return Promise.resolve(matched.token)
}

export function mockRegister() {
    return Promise.resolve({ message: '注册成功' })
}

// 当前演示账号：按 localStorage 中的 token 区分，刷新后保持角色
function currentMockAccount() {
    let token = ''
    try { token = localStorage.getItem('token') || '' } catch (e) { token = '' }
    const matched = MOCK_ACCOUNTS.find(a => a.token === token)
    return matched || MOCK_ACCOUNTS[0]
}

// 当前演示账号对应的 user._id：站内消息按登录账号隔离
function currentMockUserId() {
    const acc = currentMockAccount()
    if (acc.key === 'merchant') return mockChenProfile.id
    if (acc.key === 'admin') return USER_IDS.admin1
    return mockZhangProfile.id
}

// 当前登录者的服务商档案：陈同学（服务商演示账号）→ 拾序搬运队；学生 → 自己的入驻申请档案
function currentMerchant() {
    const acc = currentMockAccount()
    if (acc.key === 'merchant') return mockMerchants.find(m => m.id === 'me1') || mockMyMerchant
    return mockMyMerchant
}

export function mockGetProfile() {
    syncMockProfile()
    const acc = currentMockAccount()
    if (acc.key === 'merchant') {
        const merchant = currentMerchant()
        return Promise.resolve({
            ...mockChenProfile,
            role: 'MERCHANT',
            merchantStatus: merchant.status || 'APPROVED'
        })
    }
    if (acc.key === 'admin') {
        return Promise.resolve({
            ...mockProfile,
            id: USER_IDS.admin1,
            nickname: '平台管理员',
            phone: '138****0099',
            contact: '13800000099',
            email: acc.email,
            studentNo: '',
            realName: '平台管理员',
            role: 'ADMIN',
            merchantStatus: 'NONE'
        })
    }
    return Promise.resolve({ ...mockProfile, merchantStatus: mockMyMerchant.status })
}

// 图片上传：原型阶段在浏览器内校验格式/大小并转成 dataURL 直接展示；
// 后端就绪后改走 POST /upload（multipart/form-data），调用方拿到 { url } 即可
export function uploadImage(file) {
    if (!file) return Promise.reject(new Error('请选择图片'))
    const okTypes = ['image/jpeg', 'image/png']
    if (!okTypes.includes(file.type)) return Promise.reject(new Error('仅支持 JPG / PNG 格式图片'))
    if (file.size > 5 * 1024 * 1024) return Promise.reject(new Error('单张图片不能超过 5MB'))
    if (USE_MOCK) {
        return new Promise((resolve, reject) => {
            const reader = new FileReader()
            reader.onload = () => resolve({ url: reader.result })
            reader.onerror = () => reject(new Error('图片读取失败，请重试'))
            reader.readAsDataURL(file)
        })
    }
    const fd = new FormData()
    fd.append('file', file)
    return request.post('/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
        .then(res => ({ url: res.url || res }))
}

// 退出登录：真接口由后端清理会话；原型阶段只返回成功
export function logout() {
    return USE_MOCK ? Promise.resolve({ message: '已退出登录' }) : request.post('/user/logout')
}

// ------------------------------------------------------------
// 供 api/goods.js 调用的假逻辑
// ------------------------------------------------------------
function priceOf(item) {
    return item.tradeMode === 'RENT' ? item.rent : item.price
}

export function mockGetGoodsList(params = {}) {
    // 关键词转小写，标题 + 标签一起做模糊匹配
    const kw = (params.keyword || '').trim().toLowerCase()
    let list = MOCK_GOODS.filter(item => {
        const text = `${item.title} ${(item.tags || []).join(' ')}`.toLowerCase()
        const price = priceOf(item)
        const hasRange = (params.minPrice !== '' && params.minPrice != null) ||
            (params.maxPrice !== '' && params.maxPrice != null)
        return (!kw || text.includes(kw)) &&
            (!params.category || item.category === params.category) &&
            (!params.campus || item.campus === params.campus) &&
            (!params.building || item.building === params.building) &&
            (!params.tradeMode || item.tradeMode === params.tradeMode) &&
            (!hasRange || price != null) &&
            (params.minPrice === '' || params.minPrice == null || price >= Number(params.minPrice)) &&
            (params.maxPrice === '' || params.maxPrice == null || price <= Number(params.maxPrice))
    })
    // 排序：最新 / 价格升序 / 价格降序 / 热度
    const sort = params.sort || 'newest'
    if (sort === 'priceAsc') list = [...list].sort((a, b) => (priceOf(a) ?? 0) - (priceOf(b) ?? 0))
    else if (sort === 'priceDesc') list = [...list].sort((a, b) => (priceOf(b) ?? 0) - (priceOf(a) ?? 0))
    else if (sort === 'hot') list = [...list].sort((a, b) => (b.viewCount || 0) - (a.viewCount || 0))
    else list = [...list].sort((a, b) => String(b.createdAt || '').localeCompare(String(a.createdAt || '')))

    const page = params.page || 0
    const size = params.size || 8
    return Promise.resolve({
        content: list.slice(page * size, (page + 1) * size),
        totalElements: list.length,
        totalPages: Math.max(1, Math.ceil(list.length / size)),
        number: page,
        size
    })
}

export function mockGetGoodsDetail(id) {
    // 物品详情：MOCK_GOODS（广场物品）里找不到时，再去「我的发布」mockMyGoods 里找（m1–m3），
    // 使“我的发布”预置物品也能打开详情，同时保留浏览数累加与 VIEW 行为记录
    const item = MOCK_GOODS.find(g => g.id === id) || mockMyGoods.find(g => g.id === id)
    if (!item) return Promise.reject(new Error('物品不存在'))
    item.viewCount = (item.viewCount || 0) + 1
    recordBehavior('VIEW', item)
    return Promise.resolve(item)
}

export function mockPublishGoods(data) {
    const created = {
        ...data,
        id: 'g' + Date.now(),
        userId: mockProfile.id,
        status: 'PENDING',
        sellerName: mockProfile.nickname,
        sellerCredit: mockProfile.creditScore,
        school: data.school || mockProfile.school,
        createdAt: dateStr(),
        updatedAt: dateStr(),
        viewCount: 0,
        collectCount: 0,
        auditRemark: '',
        auditedBy: '',
        auditedAt: ''
    }
    MOCK_GOODS.unshift(created)
    // 同步到“我的发布”，演示时发布完立刻能在列表里看到
    mockMyGoods.unshift({ ...created })
    // 同步进入后台内容审核队列（对应 goods 集合 status=PENDING 的待审核物品）
    mockAuditGoods.unshift({
        id: created.id, title: created.title, category: created.category,
        sellerName: created.sellerName, status: 'PENDING', auditRemark: '',
        createdAt: created.createdAt
    })
    return Promise.resolve({ message: '发布成功，等待管理员审核' })
}

// 编辑自己发布的物品：修改后重新进入内容审核
export function updateMyGoods(id, data) {
    if (USE_MOCK) {
        const g = mockMyGoods.find(x => x.id === id)
        const pub = MOCK_GOODS.find(x => x.id === id)
        const payload = { ...data, status: 'PENDING', updatedAt: dateStr() }
        if (g) Object.assign(g, payload)
        if (pub) Object.assign(pub, payload)
        mockAuditGoods.unshift({
            id, title: payload.title || g?.title || pub?.title || '',
            category: payload.category || g?.category || pub?.category || '',
            sellerName: mockProfile.nickname, status: 'PENDING', auditRemark: ''
        })
        return Promise.resolve({ ...(pub || {}), ...(g || {}) })
    }
    return request.put(`/goods/${id}`, data)
}

export function getMyGoodsDetail(id) {
    return USE_MOCK
        ? Promise.resolve({ ...(MOCK_GOODS.find(x => x.id === id) || {}), ...(mockMyGoods.find(x => x.id === id) || {}) })
        : request.get(`/goods/${id}`)
}

// 文档：已产生预约的物品需先取消预约才能下架
export function canOfflineGoods(id) {
    if (USE_MOCK) {
        const active = mockAppoints.some(a => a.goodsId === id && a.status !== 'CANCELLED' && a.status !== 'EXPIRED')
        return Promise.resolve({ canOffline: !active, reason: active ? '该物品有进行中的预约，请先取消后再下架' : '' })
    }
    return request.get(`/goods/${id}/can-offline`).then(res => (res && res.canOffline !== undefined ? res.canOffline : res))
}

// 行为记录：浏览、收藏、求购、成单都写入，供首页推荐计算
export function recordBehavior(type, goodsOrData) {
    if (!USE_MOCK) return
    const g = typeof goodsOrData === 'object' ? goodsOrData : MOCK_GOODS.find(x => x.id === goodsOrData)
    const map = { view: 'VIEW', VIEW: 'VIEW', collect: 'COLLECT', COLLECT: 'COLLECT', wantBuy: 'WANT_BUY', WANT_BUY: 'WANT_BUY', deal: 'COMPLETE', COMPLETE: 'COMPLETE', APPOINT: 'APPOINT' }
    mockBehaviors.unshift({
        id: 'bh' + Date.now() + Math.floor(Math.random() * 1000),
        userId: mockProfile.id,
        goodsId: g ? g.id : '',
        type: map[type] || 'VIEW',
        category: g ? g.category : (goodsOrData.category || ''),
        refId: '',
        day: dateStr(),
        school: mockProfile.school,
        campus: g ? g.campus : mockProfile.campus,
        createdAt: dateStr()
    })
}

// 个性化推荐：按行为矩阵偏好打分；新用户无行为时按校区热度与分类偏好兜底，保证首页不留空
export function getRecommendations(limit = 4) {
    if (!USE_MOCK) return request.get('/recommend/home', { params: { limit } }).then(res => res?.items || [])
    const prefs = {}
    const weights = { VIEW: 1, COLLECT: 3, WANT_BUY: 3, COMPLETE: 5, APPOINT: 2 }
    mockBehaviors.forEach(b => {
        if (b.category) prefs[b.category] = (prefs[b.category] || 0) + (weights[b.type] || 1)
    })
    const ranked = MOCK_GOODS.filter(g => g.status === 'ON_SALE').map(g => ({
        ...g,
        score: (prefs[g.category] || 0) + (g.viewCount || 0) / 100
    })).sort((a, b) => b.score - a.score)
    return Promise.resolve(ranked.slice(0, limit))
}

// 热门推荐：按收藏与浏览量排序（未登录/无行为兜底）
export function getHotRecommendations(limit = 4) {
    if (!USE_MOCK) return request.get('/recommend/hot', { params: { limit } }).then(res => res?.items || [])
    const ranked = MOCK_GOODS
        .filter(g => g.status === 'ON_SALE')
        .map(g => ({ ...g, cover: g.cover || (g.images && g.images[0]) || '', score: (g.collectCount || 0) * 3 + (g.viewCount || 0) }))
        .sort((a, b) => b.score - a.score)
    return Promise.resolve(ranked.slice(0, limit))
}

// 卖家历史评价与同类物品推荐
export function getSellerReviews(sellerId) {
    if (!USE_MOCK) return request.get(`/evaluate/user/${sellerId}`, { params: { page: 0, size: 100 } }).then(res => (Array.isArray(res) ? res : (res?.content ?? [])))
    return Promise.resolve(mockSellerReviews.filter(r => String(r.toUserId) === String(sellerId) || r.sellerName === sellerId))
}

export function getSimilarGoods(goodsId, limit = 4) {
    if (!USE_MOCK) return request.get(`/goods/${goodsId}/similar`, { params: { limit } }).then(res => (Array.isArray(res) ? res : (res?.content ?? [])))
    const g = MOCK_GOODS.find(x => x.id === goodsId)
    const category = g ? g.category : goodsId
    const exclude = g ? g.id : ''
    return Promise.resolve(MOCK_GOODS.filter(x => x.category === category && x.id !== exclude && x.status === 'ON_SALE').slice(0, limit))
}
// 服务项目：当前服务商自己的服务
export function getMyServices() {
    if (!USE_MOCK) return request.get('/merchant/service', { params: { page: 0, size: 100 } }).then(res => (Array.isArray(res) ? res : (res?.content ?? [])))
    return Promise.resolve(mockServices.filter(s => s.merchantId === currentMerchant().id))
}

// ------------------------------------------------------------
// 扩展页面接口：开关注明为 true 时走假数据，false 时走真接口
// ------------------------------------------------------------
export function getProfile() {
    return USE_MOCK ? mockGetProfile() : request.get('/user/me')
}

export function updateProfile(data) {
    if (USE_MOCK) {
        Object.assign(mockProfile, data, { updatedAt: dateStr() })
        return Promise.resolve({ ...mockProfile })
    }
    return request.put('/user/me', data)
}

// 实名核验提交后进入待审核队列，由管理员审核后置为已实名
export function submitVerify(data) {
    if (USE_MOCK) {
        mockProfile.realNameStatus = 'PENDING'
        mockProfile.realNameRejectReason = ''
        mockProfile.studentNo = data.studentNo || data.studentId || mockProfile.studentNo
        mockProfile.realName = data.realName
        mockProfile.college = data.college
        mockProfile.building = data.building
        mockProfile.campus = data.campus || mockProfile.campus
        mockProfile.contact = data.contact || mockProfile.contact
        const u = mockAdminUsers.find(x => x.id === mockProfile.id)
        if (u) {
            u.realNameStatus = 'PENDING'
            u.realNameRejectReason = ''
            u.studentNo = data.studentNo || data.studentId || u.studentNo
            u.college = data.college
            u.realName = data.realName
            if (data.campus) u.campus = data.campus
            if (data.building) u.building = data.building
            if (data.contact) u.contact = data.contact
        }
        return Promise.resolve({ message: '已提交，等待管理员审核' })
    }
    return request.post('/user/verify', data)
}

export function getMyGoods() {
    return USE_MOCK ? Promise.resolve([...mockMyGoods]) : request.get('/goods/mine')
}

export function updateGoodsStatus(id, status) {
    if (USE_MOCK) {
        const g = mockMyGoods.find(x => x.id === id)
        const pub = MOCK_GOODS.find(x => x.id === id)
        if (g) g.status = status
        if (pub) pub.status = status
        return Promise.resolve({ ...(pub || {}), ...(g || {}) })
    }
    return request.put(`/goods/${id}/status`, { status })
}

// 过期未确认/未完成的预约自动失效
function refreshExpiredAppoints() {
    const today = dateStr()
    mockAppoints.forEach(a => {
        const at = a.appointTime || a.time || ''
        if ((a.status === 'PENDING' || a.status === 'CONFIRMED') && at.slice(0, 10) < today) {
            a.status = 'EXPIRED'
        }
    })
    mockServiceAppoints.forEach(a => {
        const at = a.appointTime || a.time || ''
        if ((a.status === 'PENDING' || a.status === 'CONFIRMED') && at.slice(0, 10) < today) {
            a.status = 'EXPIRED'
        }
    })
}

export function getAppoints() {
    if (USE_MOCK) { refreshExpiredAppoints(); return Promise.resolve(mockAppoints.map(a => ({ ...a, chatSessionId: makeSessionId(a.fromUserId, a.toUserId) }))) }
    return request.get('/appoint')
}


// 卖家确认预约：待确认 → 已确认，物品转为已预约
function canActAppoint(a) {
    const me = mockProfile.id
    if (mockAppoints.includes(a)) return a.fromUserId === me || a.toUserId === me
    return a.fromUserId === me || a.toUserId === me || currentMerchant().id === a.merchantId
}

function ensureServiceChatSession(a) {
    const sid = makeSessionId(a.fromUserId, a.toUserId)
    if (!mockChatSessions[sid]) {
        mockChatSessions[sid] = {
            sellerName: a.merchantName || '服务商', sellerId: a.toUserId || '',
            goodsId: '', goodsTitle: `服务预约：${a.serviceName}`, appointId: a.id, kind: 'service'
        }
    }
    if (!mockChats[sid]) mockChats[sid] = []
}

export function confirmAppoint(id) {
    if (USE_MOCK) {
        const a = mockAppoints.find(x => x.id === id)
        const sa = !a ? mockServiceAppoints.find(x => x.id === id) : null
        const target = a || sa
        if (!target) return Promise.reject(new Error('预约不存在'))
        const allowed = sa ? currentMerchant().id === sa.merchantId : target.toUserId === mockProfile.id
        if (!allowed) return Promise.reject(new Error('只有接收方可以确认预约'))
        if (target.status !== 'PENDING') return Promise.reject(new Error('当前状态不可确认'))
        if (a) {
            const goods = MOCK_GOODS.find(g => g.id === a.goodsId)
            if (goods && goods.status !== 'ON_SALE') return Promise.reject(new Error('该物品已被其他有效预约占用，请选择其他物品'))
        }
        target.status = 'CONFIRMED'
        target.fromConfirmed = false
        target.toConfirmed = false
        if (a) {
            const goods = MOCK_GOODS.find(g => g.id === a.goodsId)
            if (goods) goods.status = 'RESERVED'
        }
        if (sa) ensureServiceChatSession(sa)
        pushMessage('APPOINT', `你已确认与${target.other}的预约「${target.goodsTitle || target.serviceName}」`, 'APPOINT', target.id)
        return Promise.resolve({ ...target })
    }
    return request.put(`/appoint/${id}/confirm`)
}

// 取消预约：必须填写原因
export function cancelAppoint(id, reason) {
    if (!reason || !String(reason).trim()) return Promise.reject(new Error('取消预约需要填写原因'))
    if (USE_MOCK) {
        const a = mockAppoints.find(x => x.id === id)
        const sa = !a ? mockServiceAppoints.find(x => x.id === id) : null
        const target = a || sa
        if (!target) return Promise.reject(new Error('预约不存在'))
        if (!['PENDING', 'CONFIRMED'].includes(target.status)) return Promise.reject(new Error('当前状态不可取消'))
        if (a && a.tradeMode === 'RENT' && a.stage && a.stage !== 'HANDOVER') return Promise.reject(new Error('租赁物品已交付，不能取消，请通过归还流程结束'))
        target.status = 'CANCELLED'
        target.cancelReason = reason
        if (a) {
            const goods = MOCK_GOODS.find(g => g.id === a.goodsId)
            const stillActive = mockAppoints.some(x => x.goodsId === a.goodsId && ['PENDING', 'CONFIRMED'].includes(x.status))
            if (goods && !stillActive && ['RESERVED', 'PENDING'].includes(goods.status)) goods.status = 'ON_SALE'
        }
        pushMessage('APPOINT', `「${target.goodsTitle || target.serviceName}」的预约已取消，原因：${reason}`, 'APPOINT', target.id)
        return Promise.resolve({ ...target })
    }
    return request.put(`/appoint/${id}/cancel`, { reason })
}

// 站内消息统一入口（对应 notice 集合：type/bizType/bizId）
function pushMessage(type, content, bizType = '', bizId = '', targetUserId = '') {
    mockMessages.unshift({
        id: 'n' + Date.now() + Math.floor(Math.random() * 1000),
        userId: targetUserId || currentMockUserId(),
        type,
        title: {
            MATCH: '求购撮合', APPOINT: '预约通知', EVALUATE: '评价提醒', SYSTEM: '系统通知'
        }[type] || '站内通知',
        content,
        bizType,
        bizId,
        read: false,
        school: mockProfile.school,
        campus: mockProfile.campus,
        createdAt: nowDateTime()
    })
}

// 改期：发起方提出申请，对方回应接受后更新时间和地点
export function rescheduleAppoint(id, time, place) {
    if (USE_MOCK) {
        const a = mockAppoints.find(x => x.id === id) || mockServiceAppoints.find(x => x.id === id)
        if (!a) return Promise.reject(new Error('预约不存在'))
        if (!canActAppoint(a)) return Promise.reject(new Error('无权操作该预约'))
        if (!['PENDING', 'CONFIRMED'].includes(a.status)) return Promise.reject(new Error('当前状态不可改期'))
        if (a.tradeMode === 'RENT' && ['IN_USE', 'RETURNING'].includes(a.stage)) return Promise.reject(new Error('租赁物品已交付，不能改期'))
        if (!time) return Promise.reject(new Error('请填写新的预约时间'))
        if (a.reschedule && a.reschedule.status === 'PENDING') return Promise.reject(new Error('已有待处理的改期申请，请等待对方回应'))
        a.reschedule = { proposedTime: time, place: place || a.pickupPlace, proposedBy: mockProfile.id, proposedAt: nowDateTime(), status: 'PENDING' }
        pushMessage('APPOINT', `你已发起「${a.goodsTitle || a.serviceName}」的改期申请，等待对方确认`, 'APPOINT', a.id)
        return Promise.resolve({ ...a })
    }
    return request.put(`/appoint/${id}/reschedule`, { time, place })
}

// 对方回应改期申请
export function respondReschedule(id, accept) {
    if (USE_MOCK) {
        const a = mockAppoints.find(x => x.id === id) || mockServiceAppoints.find(x => x.id === id)
        if (!a) return Promise.reject(new Error('预约不存在'))
        if (!canActAppoint(a)) return Promise.reject(new Error('无权操作该预约'))
        const req = a.reschedule
        if (!req || req.status !== 'PENDING') return Promise.reject(new Error('没有待处理的改期申请'))
        if (req.proposedBy === mockProfile.id) return Promise.reject(new Error('改期申请需由对方回应'))
        if (accept) {
            if (!a.originalAppointTime) a.originalAppointTime = a.appointTime
            a.appointTime = req.proposedTime
            a.pickupPlace = req.place || a.pickupPlace
            req.status = 'ACCEPTED'
            pushMessage('APPOINT', `对方已同意「${a.goodsTitle || a.serviceName}」改期，预约时间已更新为 ${req.proposedTime}`, 'APPOINT', a.id)
        } else {
            req.status = 'REJECTED'
            pushMessage('APPOINT', `对方未同意「${a.goodsTitle || a.serviceName}」的改期申请`, 'APPOINT', a.id)
        }
        req.respondedAt = nowDateTime()
        return Promise.resolve({ ...a })
    }
    return request.put(`/appoint/${id}/reschedule/respond`, { accept })
}

// 完成交付：普通交易直接完成；RENT 由买家确认起租与归还、卖家确认收货后完成；服务由学生/商家确认完成
export function completeAppoint(id, fulfillment) {
    if (USE_MOCK) {
        const me = mockProfile.id
        const a = mockAppoints.find(x => x.id === id)
        const sa = !a ? mockServiceAppoints.find(x => x.id === id) : null
        const target = a || sa
        if (!target) return Promise.reject(new Error('预约不存在'))
        if (!canActAppoint(target)) return Promise.reject(new Error('无权操作该预约'))
        if (a) {
            if (a.status !== 'CONFIRMED') return Promise.reject(new Error('请等待对方确认预约后再完成交付'))
            const isFrom = a.fromUserId === me
            const isTo = a.toUserId === me
            if (a.tradeMode === 'RENT') {
                if (a.stage === 'HANDOVER') {
                    if (!isFrom && !isTo) return Promise.reject(new Error('无权操作该预约'))
                    if (isFrom) a.fromConfirmed = true
                    else a.toConfirmed = true
                    if (a.fromConfirmed && a.toConfirmed) {
                        a.stage = 'IN_USE'
                        a.fromConfirmed = false
                        a.toConfirmed = false
                    }
                } else if (a.stage === 'IN_USE') {
                    if (!isFrom) return Promise.reject(new Error('归还需由发起方（买家）确认'))
                    a.stage = 'RETURNING'
                    a.fromConfirmed = false
                    a.toConfirmed = false
                } else if (a.stage === 'RETURNING') {
                    if (!isTo) return Promise.reject(new Error('归还后需由接收方（卖家）确认收货'))
                    a.stage = null
                    a.status = 'COMPLETED'
                    a.fulfilledAt = dateStr()
                    a.evaluateDeadline = addDays(dateStr(), 7)
                } else {
                    return Promise.reject(new Error('当前状态不可完成'))
                }
            } else {
                if (isFrom) a.fromConfirmed = true
                else if (isTo) a.toConfirmed = true
                if (a.fromConfirmed && a.toConfirmed) {
                    a.status = 'COMPLETED'
                    a.fulfilledAt = dateStr()
                    a.evaluateDeadline = addDays(dateStr(), 7)
                    a.stage = null
                }
            }
            a.updatedAt = dateStr()
            const goods = MOCK_GOODS.find(g => g.id === a.goodsId)
            if (a.status === 'COMPLETED' && goods) goods.status = a.tradeMode === 'RENT' ? 'ON_SALE' : 'COMPLETED'
            if (a.status === 'COMPLETED') {
                mockFulfillments[id] = fulfillment
                recordBehavior('COMPLETE', { category: goods?.category || 'TEXTBOOK', campus: goods?.campus || '' })
                pushMessage('APPOINT', `「${a.goodsTitle}」已完成，请在 7 天内完成评价`, 'APPOINT', a.id)
            }
            return Promise.resolve({ ...a })
        }
        if (sa.status !== 'CONFIRMED') return Promise.reject(new Error('请等待商家确认预约后再完成'))
        if (me === sa.fromUserId) sa.fromConfirmed = true
        else if (me === sa.toUserId) sa.toConfirmed = true
        else return Promise.reject(new Error('无权操作该预约'))
        if (sa.fromConfirmed && sa.toConfirmed) {
            sa.status = 'COMPLETED'
            sa.stage = null
            sa.fulfilledAt = dateStr()
            sa.evaluateDeadline = addDays(dateStr(), 7)
            mockFulfillments[id] = fulfillment || {}
            pushMessage('APPOINT', `「${sa.serviceName}」服务已完成，请在 7 天内完成评价`, 'APPOINT', sa.id)
        }
        return Promise.resolve({ ...sa })
    }
    return request.put(`/appoint/${id}/complete`, fulfillment)
}

export function getFulfillment(id) {
    if (USE_MOCK) return Promise.resolve({ ...(mockFulfillments[id] || {}) })
    return request.get(`/appoint/${id}/fulfillment`)
}


// 预约详情：商品预约与服务预约统一入口，供详情页 / 评价页使用
export function getAppointDetail(id) {
    if (USE_MOCK) {
        refreshExpiredAppoints()
        const goods = mockAppoints.find(a => a.id === id)
        if (goods) {
            return getFulfillment(id).then(f => ({ ...goods, kind: 'goods', fulfillment: f, chatSessionId: makeSessionId(goods.fromUserId, goods.toUserId) }))
        }
        const svc = mockServiceAppoints.find(a => a.id === id)
        if (svc) return Promise.resolve({ ...svc, kind: 'service', fulfillment: mockFulfillments[id] || {}, chatSessionId: makeSessionId(svc.fromUserId, svc.toUserId) })
        return Promise.reject(new Error('预约不存在'))
    }
    return request.get(`/appoint/${id}`)
}

export function getCollects() {
    return USE_MOCK ? Promise.resolve([...mockCollects]) : request.get('/collect')
}

// 收藏列表分页
export function getCollectsPage(page = 0, size = 5) {
    if (!USE_MOCK) return request.get('/collect/page', { params: { page, size } })
    return Promise.resolve({
        content: mockCollects.slice(page * size, (page + 1) * size),
        totalElements: mockCollects.length
    })
}

export function cancelCollect(id) {
    if (USE_MOCK) {
        const i = mockCollects.findIndex(x => x.id === id)
        if (i >= 0) mockCollects.splice(i, 1)
        return Promise.resolve({ message: '已取消收藏' })
    }
    return request.delete(`/collect/${id}`)
}

export function isCollected(goodsId) {
    return USE_MOCK
        ? Promise.resolve(mockCollects.some(c => c.goodsId === goodsId))
        : request.get(`/collect/check/${goodsId}`)
}

export function addCollect(goods) {
    if (USE_MOCK) {
        if (!mockCollects.some(c => c.goodsId === goods.id)) {
            mockCollects.unshift({
                id: 'c' + Date.now(),
                userId: mockProfile.id,
                goodsId: goods.id,
                school: goods.school || mockProfile.school,
                campus: goods.campus || mockProfile.campus,
                createdAt: dateStr(),
                // 以下为联表展示字段
                title: goods.title,
                price: goods.tradeMode === 'RENT' ? `出租 ¥${goods.rent}/天` :
                    (goods.tradeMode === 'SELL' ? `¥${goods.price}` : '置换/赠送')
            })
            recordBehavior('COLLECT', goods)
        }
        return Promise.resolve({ message: '收藏成功' })
    }
    return request.post('/collect', { goodsId: goods.id })
}

export function removeCollect(goodsId) {
    if (USE_MOCK) {
        const i = mockCollects.findIndex(c => c.goodsId === goodsId)
        if (i >= 0) mockCollects.splice(i, 1)
        return Promise.resolve({ message: '已取消收藏' })
    }
    return request.delete(`/collect/goods/${goodsId}`)
}

export function getMessages() {
    if (!USE_MOCK) return request.get('/message')
    const uid = currentMockUserId()
    return Promise.resolve(mockMessages.filter(m => m.userId === uid))
}

export function getUnreadCount() {
    if (!USE_MOCK) return request.get('/unread-count').then(res => (typeof res === 'number' ? res : (res?.count ?? 0)))
    const uid = currentMockUserId()
    return Promise.resolve(mockMessages.filter(m => m.userId === uid && !m.read).length)
}

export function readMessage(id) {
    if (USE_MOCK) {
        const m = mockMessages.find(x => x.id === id)
        if (m) m.read = true
        return Promise.resolve({ ...m })
    }
    return request.put(`/message/${id}/read`)
}

export function readAllMessages() {
    if (USE_MOCK) {
        const uid = currentMockUserId()
        mockMessages.forEach(m => { if (m.userId === uid) m.read = true })
        return Promise.resolve({ message: '已全部标为已读' })
    }
    return request.put('/notice/read-all')
}

// 我的会话列表（ChatSessionVO + lastContent / lastTime / unreadCount）
export function getChatSessions() {
    if (!USE_MOCK) return request.get('/chat/sessions')
    const uid = currentMockUserId()
    const out = []
    Object.entries(mockChatSessions).forEach(([sessionId, meta]) => {
        const ids = String(sessionId).split('_')
        const msgs = mockChats[sessionId] || []
        const involved = ids.includes(uid) || msgs.some(m => (m.participants || []).includes(uid))
        if (!involved) return
        const peerId = meta.sellerId || ids.find(id => id !== uid) || ''
        const u = mockAdminUsers.find(x => x.id === peerId)
        const last = msgs[msgs.length - 1]
        out.push({
            ...meta,
            sessionId,
            sellerId: peerId,
            sellerName: meta.sellerName || (u && u.nickname) || '同学',
            lastContent: last ? last.content : '',
            lastTime: last ? last.createdAt : '',
            unreadCount: msgs.filter(m => m.receiverId === uid && !m.read).length
        })
    })
    return Promise.resolve(out.sort((a, b) => String(b.lastTime || '').localeCompare(String(a.lastTime || ''))))
}

// 按会话 ID 分页加载聊天记录（最新一页在末尾，可向上翻页）
export function getChatPage(sessionId, page = 0, size = 10) {
    if (!USE_MOCK) return request.get(`/chat/${sessionId}/page`, { params: { page, size } })
    const all = mockChats[sessionId] || []
    const end = Math.max(0, all.length - page * size)
    const start = Math.max(0, end - size)
    return Promise.resolve({ content: all.slice(start, end), totalElements: all.length })
}

export function sendChat(appointId, text, type = 'text') {
    if (USE_MOCK) {
        const ctx = mockChatSessions[appointId] || {}
        const firstMsg = (mockChats[appointId] || [])[0]
        const peerId = ctx.sellerId || (firstMsg ? firstMsg.participants.find(id => id !== mockProfile.id) : '') || ''
        const msg = {
            id: 't' + Date.now(),
            sessionId: appointId,
            participants: [mockProfile.id, peerId],
            senderId: mockProfile.id,
            receiverId: peerId,
            content: text,
            msgType: type === 'image' ? 'IMAGE' : 'TEXT',
            read: false,
            school: mockProfile.school,
            campus: mockProfile.campus,
            createdAt: nowDateTime()
        }
        ;(mockChats[appointId] = mockChats[appointId] || []).push(msg)
        return Promise.resolve(msg)
    }
    return request.post(`/chat/${appointId}`, { text, type })
}

export function getChatSession(sessionId) {
    if (!USE_MOCK) return request.get(`/chat/${sessionId}/session`)
    // 历史服务预约没有预建会话，首次进入 svc-{预约id} 时懒创建
    if (!mockChatSessions[sessionId] && String(sessionId).startsWith('svc-')) {
        const appointId = String(sessionId).slice(4)
        const a = mockServiceAppoints.find(x => x.id === appointId)
        if (a) {
            sessionId = makeSessionId(a.fromUserId, a.toUserId)
            const merchant = mockMerchants.find(m => m.id === a.merchantId) || {}
            mockChatSessions[sessionId] = {
                sellerName: a.merchantName || merchant.name || '服务商',
                sellerId: merchant.userId || '',
                goodsId: '',
                goodsTitle: `服务预约：${a.serviceName || a.targetSnapshot?.title || '校园服务'}`,
                appointId: a.id,
                kind: 'service'
            }
            if (!mockChats[sessionId]) {
                mockChats[sessionId] = [{
                    id: 't' + Date.now(), sessionId, participants: [mockProfile.id, merchant.userId || ''],
                    senderId: mockProfile.id, receiverId: merchant.userId || '',
                    content: `你好，我想预约「${a.serviceName || a.targetSnapshot?.title || '校园服务'}」，时间 ${a.appointTime || ''}，地点 ${a.pickupPlace || ''}`,
                    msgType: 'TEXT', read: false, school: mockProfile.school, campus: mockProfile.campus, createdAt: a.createdAt || nowDateTime()
                }]
            }
        }
    }
    if (!mockChatSessions[sessionId] && String(sessionId).split('_').length === 2) {
        const ids = String(sessionId).split('_')
        const peerId = ids.find(id => id !== mockProfile.id) || ''
        const merchant = mockMerchants.find(m => m.userId === peerId)
        if (merchant) {
            const a = mockServiceAppoints.filter(x =>
                (x.fromUserId === mockProfile.id && x.toUserId === peerId) ||
                (x.toUserId === mockProfile.id && x.fromUserId === peerId)
            ).slice(-1)[0]
            mockChatSessions[sessionId] = {
                sellerName: merchant.name || '服务商',
                sellerId: peerId,
                goodsId: '',
                goodsTitle: a ? `服务预约：${a.serviceName || a.targetSnapshot?.title || '校园服务'}` : '校园服务',
                appointId: a ? a.id : '',
                kind: 'service'
            }
        }
    }
    if (!mockChatSessions[sessionId] && mockChats[sessionId] && mockChats[sessionId].length) {
        const list = mockChats[sessionId]
        const peerId = [...new Set(list.flatMap(m => m.participants))].find(id => id !== mockProfile.id) || ''
        const peer = mockAdminUsers.find(u => u.id === peerId)
        mockChatSessions[sessionId] = {
            sellerName: (peer && peer.nickname) || (mockMerchants.find(m => m.userId === peerId) || {}).name || '同学',
            sellerId: peerId, goodsId: '', goodsTitle: '', appointId: '', kind: 'goods'
        }
    }
    return Promise.resolve({ ...(mockChatSessions[sessionId] || { sellerName: '卖家', goodsId: '', goodsTitle: '', appointId: '' }) })
}

// 详情页点「我想要」：建立/复用与卖家的私聊会话并发一条打招呼消息
export function startChatWithSeller(goods) {
    const sessionId = makeSessionId(mockProfile.id, goods.userId || '')
    if (USE_MOCK) {
        mockChatSessions[sessionId] = {
            sellerName: goods.sellerName || '卖家',
            sellerId: goods.userId || '',
            goodsId: goods.id,
            goodsTitle: goods.title,
            appointId: ''
        }
        const list = mockChats[sessionId] || (mockChats[sessionId] = [])
        if (list.length === 0) {
            list.push({
                id: 't' + Date.now(), sessionId, participants: [mockProfile.id, goods.userId || ''],
                senderId: mockProfile.id, receiverId: goods.userId || '',
                content: `你好，我想要《${goods.title}》，方便聊聊吗？`, msgType: 'TEXT',
                read: false, school: mockProfile.school, campus: mockProfile.campus, createdAt: nowDateTime()
            })
        }
        if (!mockMessages.some(m => m.bizType === 'GOODS' && m.bizId === goods.id)) {
            mockMessages.unshift({
                id: 'n' + Date.now(), userId: mockProfile.id, type: 'MATCH', title: '求购撮合',
                content: `你发送了想要《${goods.title}》的消息，可继续与卖家私聊`,
                bizType: 'GOODS', bizId: goods.id, read: false,
                school: mockProfile.school, campus: mockProfile.campus, createdAt: nowDateTime()
            })
        }
        return Promise.resolve(sessionId)
    }
    return request.post('/chat/session', { goodsId: goods.id }).then(res => res.sessionId)
}

export function hasEvaluated(appointId) {
    return USE_MOCK
        ? Promise.resolve(mockEvaluates.some(e => e.appointId === appointId))
        : request.get(`/evaluate/check/${appointId}`).then(res => (typeof res === 'boolean' ? res : !!res?.evaluated))
}

// 评价资格与截止时间（7 天内）
export function getEvaluateCheck(appointId) {
    if (USE_MOCK) {
        const a = mockAppoints.find(x => x.id === appointId) || mockServiceAppoints.find(x => x.id === appointId)
        const evaluated = mockEvaluates.concat(mockServiceEvaluates).some(e => e.appointId === appointId)
        const deadline = a?.evaluateDeadline || (a?.fulfilledAt ? addDays(a.fulfilledAt, 7) : '')
        const today = dateStr()
        const canEvaluate = !!a && a.status === 'COMPLETED' && !evaluated && (!deadline || today <= deadline)
        return Promise.resolve({ evaluated, deadline, canEvaluate })
    }
    return request.get(`/evaluate/check/${appointId}`)
}

export function submitEvaluate(data) {
    if (USE_MOCK) {
        if (mockEvaluates.some(e => e.appointId === data.appointId)) {
            return Promise.reject(new Error('同一预约只能评价一次'))
        }
        const appoint = mockAppoints.find(a => a.id === data.appointId)
        if (!appoint) return Promise.reject(new Error('预约不存在'))
        if (appoint.status !== 'COMPLETED') return Promise.reject(new Error('完成履约后才能评价'))
        if (appoint.fromUserId !== mockProfile.id) return Promise.reject(new Error('只有发起方可以评价'))
        if (appoint.evaluateDeadline && dateStr() > appoint.evaluateDeadline) return Promise.reject(new Error('评价已超时，无法再评价'))
        mockEvaluates.push({
            id: 'e' + Date.now(), appointId: data.appointId,
            fromUserId: mockProfile.id, toUserId: appoint?.toUserId || '',
            goodsId: appoint?.goodsId || '', serviceId: '', merchantId: '',
            score: data.score, content: data.content, images: data.images || [],
            reply: '', replyAt: '',
            school: mockProfile.school, campus: mockProfile.campus, createdAt: dateStr()
        })
        // 评价累计为信用分，并进入被评价卖家的历史评价列表
        creditTo(appoint?.toUserId, Number(data.score || 5))
        mockSellerReviews.unshift({
            id: 'sr-e' + Date.now(), appointId: data.appointId,
            fromUserId: mockProfile.id, toUserId: appoint?.toUserId || '',
            goodsId: appoint?.goodsId || '', serviceId: '', merchantId: '',
            score: data.score, content: data.content, images: data.images || [],
            reply: '', replyAt: '',
            school: mockProfile.school, campus: mockProfile.campus, createdAt: dateStr(),
            // 联表展示字段
            sellerName: appoint ? appoint.other : '李同学'
        })
        return Promise.resolve({ message: '评价成功' })
    }
    return request.post('/evaluate', data)
}

function normText(v) {
    return String(v || '').toLowerCase().replace(/[\s（）()《》【】\[\]，,。.、_\-+]/g, '')
}

// 求购关键词与物品标题/标签的关键词命中（连续两字命中即可），避免只按分类把无关物品匹配进来
function titleHit(want, text) {
    const a = normText(want)
    const b = normText(text)
    if (!a) return true
    if (!b) return false
    if (b.includes(a) || a.includes(b)) return true
    for (let i = 0; i < a.length - 1; i++) {
        if (b.includes(a.slice(i, i + 2))) return true
    }
    return false
}

function wantTitle(w) {
    if (w.title) return w.title
    return (w.keywords && w.keywords[0]) || ''
}

function matchWantBuy(w) {
    const title = wantTitle(w)
    const keywords = w.keywords && w.keywords.length ? w.keywords : (title ? [title] : [])
    return MOCK_GOODS.filter(g =>
        g.status === 'ON_SALE' &&
        (!w.category || g.category === w.category) &&
        (!w.campus || g.campus === w.campus) &&
        (!w.expectPrice || priceOf(g) == null || priceOf(g) <= Number(w.expectPrice)) &&
        (!keywords.length || keywords.some(k => titleHit(k, g.title) || (g.tags || []).some(t => titleHit(k, t)) || titleHit(k, g.description)))
    )
}

export function getWantBuys() {
    if (!USE_MOCK) return request.get('/want-buy')
    return Promise.resolve(mockWantBuys.map(w => {
        const matched = w.status === 'CLOSED' ? [] : matchWantBuy(w)
        return { ...w, title: wantTitle(w), matchCount: matched.length, ownerName: w.userId === '65a000000000000000000001' ? mockProfile.nickname : (w.ownerName || '同学') }
    }))
}

// 我的求购（按当前登录账号过滤）
export function getMyWantBuys(params = {}) {
    if (!USE_MOCK) return request.get('/want-buy/mine', { params }).then(res => Array.isArray(res) ? res : (res?.content ?? []))
    const uid = currentMockUserId()
    return Promise.resolve(mockWantBuys.filter(w => w.userId === uid).map(w => {
        const matched = w.status === 'CLOSED' ? [] : matchWantBuy(w)
        return { ...w, title: wantTitle(w), matchCount: matched.length, ownerName: w.ownerName || mockProfile.nickname || '同学' }
    }))
}

export function publishWantBuy(data) {
    if (USE_MOCK) {
        const payload = {
            ...data,
            id: 'w' + Date.now(),
            userId: mockProfile.id,
            description: data.description || '',
            keywords: data.keywords && data.keywords.length ? data.keywords : (data.title ? [data.title] : []),
            expectPrice: Number(data.expectPrice ?? data.maxPrice ?? 0),
            school: mockProfile.school,
            campus: data.campus || mockProfile.campus
        }
        const matched = matchWantBuy(payload)
        const created = {
            ...payload,
            status: matched.length ? 'MATCHED' : 'OPEN',
            matchedGoodsId: matched[0]?.id || '',
            matchedAt: matched.length ? dateStr() : '',
            createdAt: dateStr(),
            updatedAt: dateStr(),
            closedAt: ''
        }
        mockWantBuys.unshift(created)
        recordBehavior('WANT_BUY', { category: payload.category, campus: payload.campus })
        // 命中后向求购方与卖家双向推送站内消息
        pushMessage('MATCH', `你的求购「${wantTitle(created)}」匹配到 ${matched.length} 件在售闲置`, 'WANT_BUY', created.id)
        matched.slice(0, 3).forEach(g => pushMessage('MATCH', `你的求购「${wantTitle(created)}」匹配到《${g.title}》，来自${g.sellerName}`, 'GOODS', g.id))
        if (matched.length) {
            pushMessage('MATCH', `有新求购「${wantTitle(created)}」与你发布的在售物品匹配，可前往沟通`, 'WANT_BUY', created.id)
        }
        return Promise.resolve({ message: '发布成功', matchCount: matched.length })
    }
    return request.post('/want-buy', data)
}

// 求购匹配结果（供求购者查看命中的在售物品）
export function getWantBuyMatches(id) {
    if (!USE_MOCK) return request.get(`/want-buy/${id}/matches`)
    const w = mockWantBuys.find(x => x.id === id)
    return Promise.resolve(w ? matchWantBuy(w) : [])
}

export function updateWantBuy(id, data) {
    if (USE_MOCK) {
        const w = mockWantBuys.find(x => x.id === id)
        if (!w) return Promise.reject(new Error('求购不存在'))
        const patch = { ...data }
        if (patch.title && !patch.keywords) patch.keywords = [patch.title]
        if (patch.maxPrice != null && patch.expectPrice == null) patch.expectPrice = Number(patch.maxPrice)
        delete patch.title
        delete patch.maxPrice
        const next = { ...w, ...patch }
        const matched = matchWantBuy(next)
        Object.assign(w, patch)
        w.updatedAt = dateStr()
        w.status = w.status === 'CLOSED' ? 'CLOSED' : (matched.length ? 'MATCHED' : 'OPEN')
        w.matchedGoodsId = matched[0]?.id || ''
        return Promise.resolve({ ...w, title: wantTitle(w), matchCount: matched.length })
    }
    return request.put(`/want-buy/${id}`, data)
}

export function closeWantBuy(id) {
    if (USE_MOCK) {
        const w = mockWantBuys.find(x => x.id === id)
        if (w) { w.status = 'CLOSED'; w.closedAt = dateStr(); w.updatedAt = dateStr() }
        return Promise.resolve({ ...w })
    }
    return request.put(`/want-buy/${id}/close`)
}

// ------------------------------------------------------------
// 服务商端接口
// ------------------------------------------------------------
export function getMerchantProfile() {
    return USE_MOCK ? Promise.resolve({ ...currentMerchant() }) : request.get('/merchant/me')
}

export function applyMerchant(data) {
    if (USE_MOCK) {
        const id = 'me' + Date.now()
        const created = {
            id,
            userId: mockProfile.id,
            name: data.name || data.shopName || '',
            contact: data.contact || '',
            licenseImage: data.licenseImage || data.qualification || '',
            serviceScope: data.serviceScope || data.scope || '',
            description: data.description || '',
            campus: data.campus || mockProfile.campus,
            school: mockProfile.school,
            status: 'PENDING',
            adminRemark: '',
            reviewedBy: '',
            reviewedAt: '',
            avgScore: 0,
            evaluateCount: 0,
            createdAt: dateStr(),
            updatedAt: dateStr()
        }
        mockMerchants.push(created)
        Object.assign(mockMyMerchant, created)
        return Promise.resolve({ message: '入驻申请已提交，等待审核' })
    }
    return request.post('/merchant/apply', data)
}

export function getServices() {
    return USE_MOCK ? Promise.resolve([...mockServices]) : request.get('/merchant/service')
}

// 学生端：所有上架（ON）的服务项目
export function getOnlineServices() {
    if (!USE_MOCK) return request.get('/service/online')
    return Promise.resolve(mockServices
        .filter(s => s.status === 'ON')
        .map(s => ({
            ...s,
            // 联表展示字段
            merchantName: (mockMerchants.find(m => m.id === s.merchantId) || {}).name || '服务商',
            shopName: (mockMerchants.find(m => m.id === s.merchantId) || {}).name || '服务商'
        })))
}

// 公开：已入驻服务商列表（APPROVED）
export function getMerchantList(params = {}) {
    if (!USE_MOCK) return request.get('/merchant/list', { params }).then(res => Array.isArray(res) ? res : (res?.content ?? []))
    return Promise.resolve(mockMerchants
        .filter(m => m.status === 'APPROVED' && (!params.campus || m.campus === params.campus))
        .map(m => ({ ...m })))
}

// 管理端：查看指定服务商的服务项目
export function getMerchantServices(merchantId) {
    if (!USE_MOCK) return request.get(`/admin/merchant/${merchantId}/services`)
    return Promise.resolve(mockServices.filter(s => s.merchantId === merchantId))
}

// 管理端：下架/恢复服务商的服务项目
export function adminUpdateServiceStatus(id, status) {
    if (USE_MOCK) {
        const s = mockServices.find(x => x.id === id)
        if (s) {
            s.status = status
            s.forcedOff = status === 'OFF'
            s.offlineReason = status === 'OFF' ? '管理员强制下架' : ''
            s.updatedAt = dateStr()
        }
        if (status === 'OFF') addLog('OFFLINE_SERVICE', `${id} 置为 ${status}`, 'SERVICE_ITEM', id)
        return Promise.resolve({ ...s })
    }
    return request.put(`/admin/service/${id}/status`, { status })
}

export function saveService(data) {
    if (USE_MOCK) {
        if (data.id) {
            const s = mockServices.find(x => x.id === data.id)
            if (s) Object.assign(s, {
                ...data,
                updatedAt: dateStr()
            })
            return Promise.resolve({ ...s })
        }
        const created = {
            ...data,
            id: 's' + Date.now(),
            merchantId: currentMerchant().id || 'me1',
            category: data.category || 'OTHER',
            campus: data.campus || mockProfile.campus,
            school: mockProfile.school,
            status: 'ON',
            forcedOff: false,
            offlineReason: '',
            createdAt: dateStr(),
            updatedAt: dateStr()
        }
        mockServices.unshift(created)
        return Promise.resolve(created)
    }
    return data.id ? request.put(`/merchant/service/${data.id}`, data) : request.post('/merchant/service', data)
}

export function updateServiceStatus(id, status) {
    if (USE_MOCK) {
        const s = mockServices.find(x => x.id === id)
        if (s) {
            s.status = status
            s.updatedAt = dateStr()
        }
        return Promise.resolve({ ...s })
    }
    return request.put(`/merchant/service/${id}/status`, { status })
}

export function getServiceAppoints() {
    return USE_MOCK ? Promise.resolve(mockServiceAppoints.map(a => ({ ...a, chatSessionId: makeSessionId(a.fromUserId, a.toUserId) }))) : request.get('/merchant/appoint')
}

// 学生端：我的服务预约
export function getMyServiceAppoints() {
    if (!USE_MOCK) return request.get('/appoint/service/mine')
    refreshExpiredAppoints()
    return Promise.resolve(mockServiceAppoints.filter(a => a.fromUserId === mockProfile.id || a.studentName === mockProfile.nickname).map(a => ({ ...a, chatSessionId: makeSessionId(a.fromUserId, a.toUserId) })))
}

// 学生端：发起服务预约
export function createServiceAppoint(data) {
    if (USE_MOCK) {
        const svc = mockServices.find(s => s.id === data.serviceId)
        if (!svc || svc.status !== 'ON') return Promise.reject(new Error('服务项目已下架'))
        const merchant = mockMerchants.find(m => m.id === svc.merchantId) || {}
        const created = {
            id: 'sa' + Date.now(),
            fromUserId: mockProfile.id,
            toUserId: merchant.userId || '',
            goodsId: '',
            serviceId: svc.id,
            merchantId: svc.merchantId,
            targetSnapshot: { title: svc.name, cover: '', price: svc.price, rent: null, rentUnit: null, deposit: 0 },
            tradeMode: 'SERVICE',
            appointTime: data.appointTime || data.time,
            pickupPlace: data.pickupPlace || data.place,
            remark: data.remark || data.note || '',
            status: 'PENDING',
            stage: null,
            fromConfirmed: false,
            toConfirmed: false,
            cancelReason: '',
            fulfilledAt: '',
            evaluateDeadline: '',
            createdAt: dateStr(),
            updatedAt: dateStr(),
            // 联表展示字段
            kind: 'service',
            isService: true,
            serviceName: svc.name,
            merchantName: merchant.name || '服务商',
            other: merchant.name || '服务商',
            studentName: mockProfile.nickname,
            reply: ''
        }
        mockServiceAppoints.unshift(created)
        const sid = makeSessionId(created.fromUserId, created.toUserId)
        mockChats[sid] = [{
            id: 't' + Date.now(), sessionId: sid, participants: [mockProfile.id, merchant.userId || ''],
            senderId: mockProfile.id, receiverId: merchant.userId || '',
            content: `你好，我想预约「${svc.name}」，时间 ${created.appointTime}，地点 ${created.pickupPlace}`,
            msgType: 'TEXT', read: false, school: mockProfile.school, campus: mockProfile.campus, createdAt: nowDateTime()
        }]
        mockChatSessions[sid] = {
            sellerName: merchant.name || '服务商', sellerId: merchant.userId || '',
            goodsId: '', goodsTitle: `服务预约：${svc.name}`, appointId: created.id, kind: 'service'
        }
        pushMessage('APPOINT', `已向「${created.merchantName}」发起「${svc.name}」服务预约，等待商家确认`, 'APPOINT', created.id)
        pushMessage('APPOINT', `${mockProfile.nickname}预约了你的「${svc.name}」服务，时间 ${created.appointTime}，地点 ${created.pickupPlace}`, 'APPOINT', created.id, created.toUserId)
        return Promise.resolve(created)
    }
    return request.post('/appoint/service', data)
}

// 学生端：取消服务预约（必须填写原因）
export function cancelServiceAppoint(id, reason) {
    if (!reason || !String(reason).trim()) return Promise.reject(new Error('取消预约需要填写原因'))
    if (USE_MOCK) {
        const a = mockServiceAppoints.find(x => x.id === id)
        if (!a) return Promise.reject(new Error('预约不存在'))
        if (!['PENDING', 'CONFIRMED'].includes(a.status)) return Promise.reject(new Error('当前状态不可取消'))
        a.status = 'CANCELLED'
        a.cancelReason = reason
        pushMessage('APPOINT', `「${a.serviceName}」服务预约已取消，原因：${reason}`, 'APPOINT', a.id, a.fromUserId)
        pushMessage('APPOINT', `「${a.serviceName}」服务预约已被对方取消，原因：${reason}`, 'APPOINT', a.id, a.toUserId)
        return Promise.resolve({ ...a })
    }
    return request.put(`/appoint/service/${id}/cancel`, { reason })
}

// 学生端：服务是否已评价 / 提交服务评价
export function hasServiceEvaluated(appointId) {
    return USE_MOCK
        ? Promise.resolve(mockServiceEvaluates.some(e => e.appointId === appointId))
        : request.get(`/evaluate/service/check/${appointId}`)
}

export function submitServiceEvaluate(data) {
    if (USE_MOCK) {
        if (mockServiceEvaluates.some(e => e.appointId === data.appointId)) {
            return Promise.reject(new Error('同一服务预约只能评价一次'))
        }
        const a = mockServiceAppoints.find(x => x.id === data.appointId)
        if (!a) return Promise.reject(new Error('预约不存在'))
        if (a.status !== 'COMPLETED') return Promise.reject(new Error('完成服务后才能评价'))
        if (a.fromUserId !== mockProfile.id) return Promise.reject(new Error('只有发起方可以评价'))
        if (a.evaluateDeadline && dateStr() > a.evaluateDeadline) return Promise.reject(new Error('评价已超时，无法再评价'))
        mockServiceEvaluates.push({
            id: 'se' + Date.now(), appointId: data.appointId,
            fromUserId: mockProfile.id, toUserId: a.toUserId || '',
            goodsId: '', serviceId: a.serviceId, merchantId: a.merchantId,
            score: data.score, content: data.content, images: data.images || [],
            reply: '', replyAt: '', school: mockProfile.school, campus: mockProfile.campus,
            createdAt: nowDateTime()
        })
        mockServiceReviews.unshift({
            id: 'sr-e' + Date.now(), appointId: data.appointId,
            fromUserId: mockProfile.id, toUserId: a.toUserId || '',
            goodsId: '', serviceId: a.serviceId, merchantId: a.merchantId,
            score: data.score, content: data.content, images: data.images || [],
            reply: '', replyAt: '', school: mockProfile.school, campus: mockProfile.campus,
            createdAt: nowDateTime(),
            // 联表展示字段
            studentName: mockProfile.nickname, serviceName: a.serviceName
        })
        creditTo(a.toUserId, Number(data.score || 5))
        pushMessage('EVALUATE', `你已完成对「${a.serviceName}」服务的评价`, 'APPOINT', a.id)
        return Promise.resolve({ message: '评价成功' })
    }
    return request.post('/evaluate/service', data)
}


export function getServiceReviews() {
    return USE_MOCK ? Promise.resolve([...mockServiceReviews]) : request.get('/merchant/review')
}

// 学生：我收到的评价（按 toUserId 过滤，合并物品与服务评价）
export function getMyReceivedEvaluates(params = {}) {
    if (!USE_MOCK) return request.get('/evaluate/my/received', { params }).then(res => Array.isArray(res) ? res : (res?.content ?? []))
    const uid = currentMockUserId()
    const goodsEvals = mockEvaluates.filter(e => e.toUserId === uid)
    const sellerEvals = mockSellerReviews.filter(e => String(e.toUserId) === String(uid))
    const svcEvals = mockServiceReviews.filter(e => e.toUserId === uid)
    const list = [...goodsEvals, ...sellerEvals, ...svcEvals].map(e => ({
        ...e,
        reviewerName: e.reviewerName || e.fromNickname || e.studentName || '同学'
    }))
    return Promise.resolve(list.sort((a, b) => String(b.createdAt || '').localeCompare(String(a.createdAt || ''))))
}

export function replyServiceReview(id, reply) {
    if (USE_MOCK) {
        const r = mockServiceReviews.find(x => x.id === id)
        if (r) { r.reply = reply; r.replyAt = nowDateTime() }
        return Promise.resolve({ ...r })
    }
    return request.put(`/merchant/review/${id}/reply`, { reply })
}

export function getMerchantStats(range = 'all') {
    if (!USE_MOCK) return request.get('/merchant/stats', { params: { range } })
    // 时间范围：只统计该范围内的预约（按创建时间估算）
    const days = { day: 1, week: 7, month: 30 }[range]
    const inRange = a => !days || (a.createdAt ? (Date.now() - new Date(a.createdAt).getTime()) / 86400000 <= days : true)
    const list = mockServiceAppoints.filter(inRange)
    const total = list.length
    const done = list.filter(a => a.status === 'COMPLETED').length
    const cancelled = list.filter(a => a.status === 'CANCELLED').length
    const avg = mockServiceReviews.length
        ? (mockServiceReviews.reduce((sum, r) => sum + r.score, 0) / mockServiceReviews.length).toFixed(1)
        : '0.0'
    const hot = mockServices.map(s => ({
        name: s.name,
        count: list.filter(a => a.serviceId === s.id).length
    })).sort((a, b) => b.count - a.count).slice(0, 5)
    const weekly = [0, 0, 0, 0, 0, 0, 0].map((_, i) => ({
        label: ['一', '二', '三', '四', '五', '六', '日'][i],
        count: list.filter(a => a.status === 'COMPLETED' && new Date(a.fulfilledAt || a.appointTime || a.createdAt).getDay() === (i + 1) % 7).length
    }))
    return Promise.resolve({ total, done, cancelled, avg, hot, weekly, range })
}

// ------------------------------------------------------------
// 管理后台操作日志
// ------------------------------------------------------------
export function addLog(action, detail, targetType = '', targetId = '') {
    if (!USE_MOCK) return
    const log = { id: 'l' + Date.now(), adminId: '65a000000000000000000099', action, detail, createdAt: nowDateTime() }
    if (targetType) log.targetType = targetType
    if (targetId) log.targetId = targetId
    mockAdminLogs.unshift(log)
}

// 管理员首页待办数量：待审核物品、待审核实名、待处理举报
export function getAdminTodo() {
    const todo = {
        auditGoods: mockAuditGoods.filter(g => g.status === 'PENDING').length,
        verifyUsers: mockAdminUsers.filter(u => u.realNameStatus === 'PENDING').length,
        reports: mockReports.filter(r => r.status === 'PENDING').length,
        merchantPending: mockMerchants.filter(m => m.status === 'PENDING').length
    }
    return USE_MOCK ? Promise.resolve(todo) : request.get('/admin/todo')
}

// ------------------------------------------------------------
// 管理后台接口
// ------------------------------------------------------------
export function getAdminUsers() {
    return USE_MOCK ? Promise.resolve([...mockAdminUsers]) : request.get('/admin/user')
}

export function auditUser(id, verifyStatus, remark = '') {
    if (USE_MOCK) {
        const u = mockAdminUsers.find(x => x.id === id)
        if (u) {
            u.realNameStatus = verifyStatus
            if (verifyStatus === 'REJECTED') u.realNameRejectReason = remark
            u.realNameReviewedBy = '65a000000000000000000099'
            u.realNameReviewedAt = nowDateTime()
        }
        for (const p of [mockZhangProfile, mockChenProfile]) {
            if (id === p.id) {
                p.realNameStatus = verifyStatus
                if (verifyStatus === 'REJECTED') p.realNameRejectReason = remark
                p.realNameReviewedBy = '65a000000000000000000099'
                p.realNameReviewedAt = nowDateTime()
            }
        }
        addLog('AUDIT_REALNAME', `${verifyStatus === 'APPROVED' ? '通过' : '驳回'} ${id} 实名认证${remark ? '：' + remark : ''}`, 'USER', id)
        return Promise.resolve({ ...u })
    }
    return request.put(`/admin/user/${id}/verify`, { verifyStatus, remark })
}

export function handleViolation(id, accountStatus, remark = '') {
    if (USE_MOCK) {
        const u = mockAdminUsers.find(x => x.id === id)
        if (u) {
            u.status = accountStatus
            u.statusReason = remark
            u.statusUpdatedBy = '65a000000000000000000099'
            u.statusUpdatedAt = nowDateTime()
        }
        addLog('PUNISH_USER', `${id} 置为 ${accountStatus}${remark ? '：' + remark : ''}`, 'USER', id)
        return Promise.resolve({ ...u })
    }
    return request.put(`/admin/user/${id}/status`, { accountStatus, remark })
}

export function getAdminMerchants() {
    return USE_MOCK ? Promise.resolve([...mockMerchants]) : request.get('/admin/merchant')
}

export function auditMerchant(id, status, remark = '') {
    if (USE_MOCK) {
        const m = mockMerchants.find(x => x.id === id)
        if (m) {
            m.status = status
            m.adminRemark = remark
            m.reviewedBy = '65a000000000000000000099'
            m.reviewedAt = nowDateTime()
            // 学生申请成为服务商：审核通过后同一账号升级为服务商，并保留全部学生功能
            if (status === 'APPROVED') {
                const u = mockAdminUsers.find(x => x.id === m.userId)
                if (u) u.role = 'MERCHANT'
                for (const p of [mockZhangProfile, mockChenProfile]) {
                    if (m.userId === p.id) p.role = 'MERCHANT'
                }
            }
        }
        // 管理员审核通过后，同步开通当前用户的服务商后台权限
        addLog('AUDIT_MERCHANT', `${id} 置为 ${status}`, 'MERCHANT', id)
        if (mockMyMerchant.id === id) {
            mockMyMerchant.status = status
            mockMyMerchant.adminRemark = remark
            mockMyMerchant.reviewedBy = '65a000000000000000000099'
            mockMyMerchant.reviewedAt = nowDateTime()
        }
        return Promise.resolve({ ...m })
    }
    return request.put(`/admin/merchant/${id}/audit`, { status, remark })
}

export function getAuditGoods() {
    return USE_MOCK ? Promise.resolve([...mockAuditGoods]) : request.get('/admin/goods/audit')
}

export function auditGoods(id, status, reason = '') {
    if (USE_MOCK) {
        const g = mockAuditGoods.find(x => x.id === id)
        if (g) {
            g.status = status
            g.auditRemark = reason
            g.auditedBy = '65a000000000000000000099'
            g.auditedAt = nowDateTime()
        }
        const real = MOCK_GOODS.find(x => x.id === id)
        if (real) {
            real.status = status === 'ON_SALE' ? 'ON_SALE' : 'REJECTED'
            real.auditRemark = reason
            real.auditedBy = '65a000000000000000000099'
            real.auditedAt = nowDateTime()
        }
        const mine = mockMyGoods.find(x => x.id === id)
        if (mine) mine.status = status === 'ON_SALE' ? 'ON_SALE' : 'REJECTED'
        addLog('AUDIT_GOODS', `${id} 置为 ${status}`, 'GOODS', id)
        return Promise.resolve({ ...g })
    }
    return request.put(`/admin/goods/${id}/audit`, { status, reason })
}

export function getReports() {
    return USE_MOCK ? Promise.resolve([...mockReports]) : request.get('/admin/report')
}

export function handleReport(id, result, action = 'RESOLVED', punishAction = 'NONE') {
    if (USE_MOCK) {
        const r = mockReports.find(x => x.id === id)
        if (!r) return Promise.reject(new Error('举报不存在'))
        if (!result || !String(result).trim()) return Promise.reject(new Error('请填写处理结果'))
        r.status = action === 'DISMISSED' ? 'DISMISSED' : 'RESOLVED'
        r.handleResult = result
        r.punishAction = action === 'DISMISSED' ? 'NONE' : (punishAction || 'NONE')
        r.handlerId = '65a000000000000000000099'
        r.handledAt = nowDateTime()
        if (action !== 'DISMISSED' && r.punishAction !== 'NONE' && r.targetOwnerId) {
            const u = mockAdminUsers.find(x => x.id === r.targetOwnerId)
            if (u) {
                u.status = r.punishAction
                u.statusReason = `举报处理：${result}`
                u.statusUpdatedBy = '65a000000000000000000099'
                u.statusUpdatedAt = nowDateTime()
            }
        }
        addLog('HANDLE_REPORT', `${id}：${result}`, 'REPORT', id)
        const msg = action === 'DISMISSED'
            ? `你提交的举报经核实暂未发现违规：${result}`
            : `你提交的举报已处理，处理结果：${result}`
        pushMessage('SYSTEM', msg, 'REPORT', id, r.reporterId || '')
        return Promise.resolve({ ...r })
    }
    return request.put(`/admin/report/${id}`, { action, result, punishAction })
}

export function getAdminStats(range = 'month') {
    const factor = range === 'day' ? 0.2 : (range === 'week' ? 0.6 : 1)
    const scaled = n => Math.max(1, Math.round(n * factor))
    const stats = {
        range,
        registerCount: scaled(mockAdminUsers.length),
        activeCount: scaled(mockAdminUsers.filter(u => u.status === 'NORMAL').length),
        goodsCount: scaled(MOCK_GOODS.length + mockAuditGoods.length),
        dealCount: scaled(mockAppoints.filter(a => a.status === 'COMPLETED').length + mockServiceAppoints.filter(a => a.status === 'COMPLETED').length),
        modes: [
            { name: '出售', count: scaled(MOCK_GOODS.filter(g => g.tradeMode === 'SELL').length) },
            { name: '出租', count: scaled(MOCK_GOODS.filter(g => g.tradeMode === 'RENT').length) },
            { name: '置换', count: scaled(MOCK_GOODS.filter(g => g.tradeMode === 'EXCHANGE').length) },
            { name: '赠送', count: scaled(MOCK_GOODS.filter(g => g.tradeMode === 'DONATE').length) }
        ],
        merchantDeals: scaled(mockServiceAppoints.filter(a => a.status === 'COMPLETED').length),
        // 近 7 天趋势（按日聚合注册、发布、成交量）
        trend: [6, 5, 4, 3, 2, 1, 0].map(d => {
            const dt = new Date(Date.now() - d * 86400000)
            return {
                date: `${dt.getMonth() + 1}-${dt.getDate()}`,
                register: d % 3 === 0 ? 2 : (d % 2 === 0 ? 1 : 0),
                goods: d % 2 === 0 ? 1 : 0,
                deal: d % 4 === 1 ? 1 : 0
            }
        })
    }
    return USE_MOCK ? Promise.resolve(stats) : request.get('/admin/stats', { params: { range } })
}

export function getNotices() {
    return USE_MOCK ? Promise.resolve([...mockNotices]) : request.get('/admin/notice')
}

export function saveNotice(data) {
    if (USE_MOCK) {
        const created = {
            ...data,
            id: 'no' + Date.now(),
            status: 'PUBLISHED',
            publisherId: '65a000000000000000000099',
            withdrawnBy: '',
            withdrawnAt: '',
            createdAt: dateStr()
        }
        mockNotices.unshift(created)
        addLog('PUBLISH_ANNOUNCEMENT', data.title || '', 'ANNOUNCEMENT', created.id)
        return Promise.resolve({ message: '公告已发布' })
    }
    return request.post('/admin/notice', data)
}


export function getLogs() {
    return USE_MOCK ? Promise.resolve([...mockAdminLogs]) : request.get('/admin/log')
}

export function refreshCache() {
    if (USE_MOCK) { addLog('REFRESH_CACHE', '清理首页推荐与分类缓存'); return Promise.resolve({ message: '缓存已刷新' }) }
    return request.post('/admin/cache/refresh')
}

export function backupData() {
    if (USE_MOCK) {
        const now = nowDateTime()
        mockBackups.unshift({ id: 'b' + Date.now(), createdAt: now, operator: '65a000000000000000000099', collections: 'user、goods、appoint、evaluate、chat_record 等', size: '2.4MB', status: 'SUCCESS' })
        addLog('BACKUP_DATA', `集合数据备份完成（${now}）`)
        return Promise.resolve({ message: '集合数据备份完成（原型模拟）' })
    }
    return request.post('/admin/backup')
}

// 管理员警告用户
export function warnUser(id, content) {
    if (USE_MOCK) {
        if (!String(content || '').trim()) return Promise.reject(new Error('请填写警告内容'))
        pushMessage('SYSTEM', `管理员向你发出警告：${content}`, '', '', id)
        addLog('PUNISH_USER', `警告用户 ${id}：${content}`, 'USER', id)
        return Promise.resolve({ message: '已发出警告' })
    }
    return request.post(`/admin/user/${id}/warn`, { content })
}

// 管理员强制下架违规物品
export function forceOfflineGoods(id, reason = '') {
    if (USE_MOCK) {
        const g = MOCK_GOODS.find(x => x.id === id)
        const mine = mockMyGoods.find(x => x.id === id)
        if (g) { g.status = 'OFFLINE'; g.auditRemark = reason; g.auditedBy = '65a000000000000000000099'; g.auditedAt = nowDateTime() }
        if (mine) { mine.status = 'OFFLINE'; mine.auditRemark = reason }
        addLog('OFFLINE_GOODS', `${id} 强制下架${reason ? '：' + reason : ''}`, 'GOODS', id)
        return Promise.resolve({ ...(g || mine || {}) })
    }
    return request.put(`/admin/goods/${id}/offline`, { reason })
}

// 撤回公告（撤回后不可恢复，需重新发布）
export function withdrawNotice(id) {
    if (USE_MOCK) {
        const n = mockNotices.find(x => x.id === id)
        if (!n) return Promise.reject(new Error('公告不存在'))
        if (n.status !== 'PUBLISHED') return Promise.reject(new Error('公告已撤回'))
        n.status = 'WITHDRAWN'
        n.withdrawnBy = '65a000000000000000000099'
        n.withdrawnAt = nowDateTime()
        addLog('WITHDRAW_ANNOUNCEMENT', `${id} 已撤回`, 'ANNOUNCEMENT', id)
        return Promise.resolve({ ...n })
    }
    return request.put(`/admin/notice/${id}/withdraw`)
}

// 登录日志（后台系统维护页展示）
export function getLoginLogs() {
    if (!USE_MOCK) return request.get('/admin/login-log')
    return Promise.resolve([...mockLoginLogs])
}

// 备份记录
export function getBackups() {
    if (!USE_MOCK) return request.get('/admin/backup')
    return Promise.resolve([...mockBackups])
}

// 我提交的举报（含处理回执）
export function getMyReports() {
    if (!USE_MOCK) return request.get('/report/mine')
    return Promise.resolve(mockReports.filter(r => r.reporterId === mockProfile.id))
}

// 学生可查看的已发布公告
export function getPublishedNotices() {
    if (!USE_MOCK) return request.get('/notice')
    return Promise.resolve(mockNotices.filter(n => n.status === 'PUBLISHED'))
}

// ------------------------------------------------------------
// 学生端扩展接口：发起预约、举报
// ------------------------------------------------------------
export function createAppoint(data) {
    if (USE_MOCK) {
        const item = MOCK_GOODS.find(g => g.id === data.goodsId)
        if (!item) return Promise.reject(new Error('物品不存在'))
        if (item.status !== 'ON_SALE') return Promise.reject(new Error('该物品当前不可预约'))
        const created = {
            id: 'a' + Date.now(),
            fromUserId: mockProfile.id,
            toUserId: item.userId || '',
            goodsId: data.goodsId,
            targetSnapshot: {
                title: item.title, cover: (item.images && item.images[0]) || '',
                price: item.price, rent: item.rent, rentUnit: item.rentUnit ?? null, deposit: item.deposit || 0
            },
            tradeMode: item.tradeMode,
            appointTime: data.appointTime || data.time,
            pickupPlace: data.pickupPlace || data.place,
            rentEndAt: data.rentEndAt || '',
            remark: data.remark || data.note || '',
            status: 'PENDING',
            stage: item.tradeMode === 'RENT' ? 'HANDOVER' : null,
            fromConfirmed: false,
            evaluateDeadline: '',
            toConfirmed: false,
            cancelReason: '',
            fulfilledAt: '',
            createdAt: dateStr(),
            updatedAt: dateStr(),
            // 联表展示字段
            other: item.sellerName || '卖家',
            goodsTitle: item.title,
            isService: false
        }
        mockAppoints.unshift(created)
        pushMessage('APPOINT', `已向${created.other}发起《${created.goodsTitle}》的预约，等待卖家确认`, 'APPOINT', created.id)
        return Promise.resolve(created)
    }
    return request.post('/appoint', data)
}

export function submitReport(data) {
    if (USE_MOCK) {
        const typeMap = { '物品': 'GOODS', '服务商': 'MERCHANT', '用户': 'USER', '评价': 'EVALUATE', '聊天记录': 'CHAT', '预约': 'APPOINT' }
        const created = {
            id: 'r' + Date.now(),
            reporterId: mockProfile.id,
            targetType: typeMap[data.targetType] || data.targetType || 'GOODS',
            targetId: data.targetId || '',
            targetOwnerId: data.targetOwnerId || '',
            targetSnapshot: data.targetSnapshot || {
                title: data.targetTitle || '', excerpt: data.excerpt || '', image: data.image || ''
            },
            category: data.category || 'OTHER',
            description: data.description || data.reason || '',
            evidenceImages: data.evidenceImages || data.images || [],
            status: 'PENDING',
            handlerId: '',
            handleResult: '',
            punishAction: 'NONE',
            handledAt: '',
            school: mockProfile.school,
            campus: data.campus || mockProfile.campus,
            createdAt: nowDateTime(),
            // 联表展示字段
            reporter: mockProfile.nickname,
            targetTitle: data.targetTitle || (data.targetSnapshot && data.targetSnapshot.title) || ''
        }
        mockReports.unshift(created)
        return Promise.resolve({ message: '举报已提交，处理结果将通过站内消息通知你' })
    }
    return request.post('/report', data)
}
