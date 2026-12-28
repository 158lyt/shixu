// 拾序——测试数据脚本（mongosh）
// 用法：
//   mongosh "mongodb://127.0.0.1:27017/shixu" seed.js
//   mongosh "mongodb://用户:密码@127.0.0.1:27017/shixu?authSource=admin" seed.js
// 说明：
//   1. 可重复执行；先清空 16 个集合，再写入固定 _id 的测试数据，结果确定。
//   2. 建集合校验器与索引请先执行 init.js；本脚本只灌数据，不管结构。
//   3. 所有测试账号的明文密码均为 123456（passwordHash = MD5(salt + 明文)）。
//   4. 数据自洽约定：
//      - goods.collectCount = 该物品在 collect 集合中的收藏条数；
//      - evaluate.merchantId 只在“被评价方是服务商”时写入，merchant.avgScore / evaluateCount 由这些评价算出；
//      - user.creditScore = 100 + Σ(score - 3) × 2（该用户收到的全部评价）；
//      - behavior 的 APPOINT / COMPLETE 只记需求方（fromUserId），并与 appoint 一一对应；
//      - appoint.activeFlag 仅在 CONFIRMED 时为 true（PENDING 不占坑、可同时存在多条申请），
//        lockGoodsIds 记录本条有效预约锁定的物品（置换为双方物品）。

const D = db.getSiblingDB("shixu");
const oid = (s) => ObjectId(s);
const I = (n) => NumberInt(n);
const now = new Date();
const daysAgo = (n) => new Date(now.getTime() - n * 86400000);
const hoursAgo = (n) => new Date(now.getTime() - n * 3600000);
const daysLater = (n) => new Date(now.getTime() + n * 86400000);
const dayOf = (d) => d.toISOString().slice(0, 10);

// ---------------------------------------------------------------- 清空
const COLS = ["user", "goods", "collect", "want_buy", "behavior", "appoint", "evaluate",
  "chat_record", "notice", "merchant", "service_item", "report", "announcement",
  "oper_log", "login_log", "sensitive_word"];
COLS.forEach((c) => D.getCollection(c).deleteMany({}));

// ---------------------------------------------------------------- 固定 ID
const U1 = "670000000000000000000001";       // 王小明 已实名学生（航空港校区）
const U2 = "670000000000000000000002";       // 李小红 未实名学生（龙泉校区）
const U_ADMIN = "670000000000000000000003";  // 管理员
const U_M1 = "670000000000000000000004";     // 服务商账号：拾光校园服务（已入驻）
const U3 = "670000000000000000000005";       // 李雷 已实名学生（航空港校区）
const U4 = "670000000000000000000006";       // 韩梅梅 已实名学生（龙泉校区）
const U_M2 = "670000000000000000000007";     // 服务商账号：校园快修站（入驻待审核）
const U5 = "670000000000000000000008";       // 赵敏 学生（实名待审核）

const G = (n) => "6710000000000000000000" + String(n).padStart(2, "0");
const A = (n) => "6720000000000000000000" + String(n).padStart(2, "0");
const E = (n) => "6730000000000000000000" + String(n).padStart(2, "0");
const W = (n) => "6740000000000000000000" + String(n).padStart(2, "0");
const M1 = "675000000000000000000001";
const M2 = "675000000000000000000002";
const S = (n) => "6760000000000000000000" + String(n).padStart(2, "0");

// ---------------------------------------------------------------- 用户（8）
const baseUser = (id, phone, salt, hash, nickname, role, realNameStatus, extra) => Object.assign({
  _id: oid(id), phone, passwordHash: hash, salt, nickname, email: null, wechatOpenId: null,
  bio: "", avatar: "", school: "成都信息工程大学", campus: "HANGKONG", building: "", college: "",
  realName: "", realNameStatus, realNameRejectReason: "",
  contact: "", privacy: { showBuilding: true, showContact: false },
  role, creditScore: I(100), status: "NORMAL", createdAt: daysAgo(30), lastLoginAt: null,
  updatedAt: now
}, extra || {});

D.user.insertMany([
  // 王小明：收到 e1(5★, +4)、e3(5★, +4)、e5(5★, +4) 共 3 条评价 → 100 + 12 = 112
  baseUser(U1, "13800000001", "sx1a2b3c4d5e6f701", "316f3c381307b162c9172e176fdb3a01", "王小明", "STUDENT", "APPROVED", {
    bio: "计算机学院大三，考研上岸后出闲置", campus: "HANGKONG", building: "3号楼", college: "计算机学院",
    studentNo: "2023010101", realName: "王小明", realNameReviewedBy: oid(U_ADMIN), realNameReviewedAt: daysAgo(25),
    creditScore: I(112), createdAt: daysAgo(40), lastLoginAt: hoursAgo(3), updatedAt: daysAgo(25)
  }),
  // 李小红：未提交实名，不写 studentNo 字段（部分唯一索引只约束字符串类型的 studentNo）
  baseUser(U2, "13800000002", "sx2a2b3c4d5e6f702", "719e5fcf2d4728ced4e022da46a860bb", "李小红", "STUDENT", "NONE", {
    campus: "LONGQUAN", building: "5号楼", createdAt: daysAgo(3), lastLoginAt: hoursAgo(1), updatedAt: daysAgo(3)
  }),
  // 管理员：不开放注册，由初始化脚本创建
  baseUser(U_ADMIN, "13900000001", "sx3a2b3c4d5e6f703", "c95ca9d60fcdc7c7827301f6106c96bd", "平台管理员", "ADMIN", "APPROVED", {
    campus: "HANGKONG", realName: "管理员", realNameReviewedAt: daysAgo(60), createdAt: daysAgo(60), lastLoginAt: hoursAgo(2)
  }),
  // 服务商账号（拾光校园服务）：收到 e4(5★, +4)、e6(4★, +2) 共 2 条评价 → 100 + 6 = 106
  baseUser(U_M1, "13900000002", "sx4a2b3c4d5e6f704", "39a9611dbb72c0bb4530e682cd7f396e", "拾光校园服务", "MERCHANT", "APPROVED", {
    campus: "HANGKONG", contact: "微信 shiguang-service", realName: "陈拾光", realNameReviewedBy: oid(U_ADMIN),
    realNameReviewedAt: daysAgo(30), creditScore: I(106), createdAt: daysAgo(31), lastLoginAt: daysAgo(1), updatedAt: daysAgo(29)
  }),
  // 李雷：收到 e2(4★, +2) → 100 + 2 = 102
  baseUser(U3, "13800000003", "sx5a2b3c4d5e6f705", "b544931a3d417d58f0e7f9de56d07cda", "李雷", "STUDENT", "APPROVED", {
    bio: "航空港校区，出教材和数码", campus: "HANGKONG", building: "5号楼", college: "经济管理学院",
    studentNo: "2023010102", realName: "李雷", realNameReviewedBy: oid(U_ADMIN), realNameReviewedAt: daysAgo(20),
    creditScore: I(102), createdAt: daysAgo(28), lastLoginAt: hoursAgo(5), updatedAt: daysAgo(20)
  }),
  // 韩梅梅：暂无收到评价 → 100
  baseUser(U4, "13800000004", "sx6a2b3c4d5e6f706", "510d8c284004681e64cb93284531062f", "韩梅梅", "STUDENT", "APPROVED", {
    bio: "龙泉校区，换季整理中", campus: "LONGQUAN", building: "6号楼", college: "外国语学院",
    studentNo: "2023010103", realName: "韩梅梅", realNameReviewedBy: oid(U_ADMIN), realNameReviewedAt: daysAgo(18),
    creditScore: I(100), createdAt: daysAgo(26), lastLoginAt: daysAgo(1), updatedAt: daysAgo(18)
  }),
  // 服务商账号（校园快修站）：入驻申请待审核
  baseUser(U_M2, "13900000003", "sx7a2b3c4d5e6f707", "064273f7a8ee0299f2a00b979c0e0e43", "校园快修站", "MERCHANT", "APPROVED", {
    campus: "LONGQUAN", contact: "电话 13900000003", realName: "周快修", realNameReviewedBy: oid(U_ADMIN),
    realNameReviewedAt: daysAgo(1), createdAt: daysAgo(1), updatedAt: daysAgo(1)
  }),
  // 赵敏：已提交实名资料，等待管理员审核（待审核实名队列）
  baseUser(U5, "13800000005", "sx8a2b3c4d5e6f708", "bf0122531eeb785d8d60dccd5f1b8523", "赵敏", "STUDENT", "PENDING", {
    campus: "LONGQUAN", building: "2号楼", college: "文学院", studentNo: "2023010104",
    realName: "赵敏", createdAt: daysAgo(2), lastLoginAt: hoursAgo(6), updatedAt: hoursAgo(8)
  })
]);

// ---------------------------------------------------------------- 闲置物品（22）
// 除 PENDING 外的物品都经过管理员审核：写入 auditedBy / auditedAt
const goodsDoc = (n, o) => {
  const created = o.createdAt;
  const base = {
    _id: oid(G(n)), userId: U1, title: "", category: "DAILY", condition: "LIKE_NEW", tradeMode: "SELL",
    price: 0, deposit: 0, rent: null, rentUnit: null, exchangeFor: null,
    campus: "HANGKONG", school: "成都信息工程大学", building: null, pickupPlace: "", images: [], tags: [], description: "",
    status: "ON_SALE", auditRemark: "", viewCount: I(0), collectCount: I(0),
    createdAt: created || daysAgo(10), updatedAt: created || daysAgo(10)
  };
  const doc = Object.assign(base, o);
  doc.userId = oid(doc.userId);
  // 楼栋默认从自提地点中识别（如“航空港校区3号宿舍楼门口” → “3号楼”），也可显式传入
  const bm = /(\d+)号(?:宿舍)?楼/.exec(doc.pickupPlace || "");
  if (!o.building) doc.building = bm ? (bm[1] + "号楼") : null;
  if (doc.status !== "PENDING" && !doc.auditedBy) {
    doc.auditedBy = oid(U_ADMIN);
    doc.auditedAt = doc.updatedAt;
  }
  return doc;
};

D.goods.insertMany([
  goodsDoc(1, { userId: U1, title: "《高等数学（第七版）上册》", category: "TEXTBOOK", condition: "LIKE_NEW", tradeMode: "SELL",
    price: 25, campus: "HANGKONG", pickupPlace: "航空港校区3号宿舍楼门口", tags: ["教材", "高数", "考研"],
    description: "大一用的同济版高数上册，只有前两章有少量铅笔笔记，其余很新。",
    viewCount: I(36), collectCount: I(0), createdAt: daysAgo(12) }),
  goodsDoc(2, { userId: U1, title: "《线性代数》同济第六版", category: "TEXTBOOK", condition: "SLIGHT_WEAR", tradeMode: "SELL",
    price: 15, campus: "HANGKONG", pickupPlace: "航空港校区3号宿舍楼门口", tags: ["教材", "线代"],
    description: "书角有一点磨损，内页干净，附送一本课后习题答案。",
    viewCount: I(20), collectCount: I(0), createdAt: daysAgo(11) }),
  goodsDoc(3, { userId: U3, title: "大学英语四级真题（含听力音频）", category: "TEXTBOOK", condition: "LIKE_NEW", tradeMode: "DONATE",
    price: 0, campus: "HANGKONG", pickupPlace: "航空港校区图书馆一楼", tags: ["四级", "英语", "免费赠送"],
    description: "四级已经过了，真题卷子基本空白，免费送给需要的学弟学妹。",
    viewCount: I(15), collectCount: I(0), createdAt: daysAgo(9) }),
  goodsDoc(4, { userId: U3, title: "87键机械键盘（青轴）", category: "ELECTRONICS", condition: "LIKE_NEW", tradeMode: "SELL",
    price: 129, campus: "LONGQUAN", pickupPlace: "龙泉校区2号宿舍楼下", tags: ["键盘", "机械键盘", "外设"],
    description: "买了不到半年，手感很好，因为换了静音键盘所以出掉，键帽无打油。",
    viewCount: I(42), collectCount: I(2), createdAt: daysAgo(8) }),
  // 租赁：price 固定为 0，押金放 deposit
  goodsDoc(5, { userId: U4, title: "降噪蓝牙耳机", category: "ELECTRONICS", condition: "SLIGHT_WEAR", tradeMode: "RENT",
    price: 0, deposit: 50, rent: 8, rentUnit: "DAY", campus: "LONGQUAN", pickupPlace: "龙泉校区6号楼门口", tags: ["耳机", "蓝牙", "租赁"],
    description: "备考、图书馆复习用，短期出租，8 元一天，押金 50 元归还时当面退还。",
    viewCount: I(28), collectCount: I(2), createdAt: daysAgo(7) }),
  goodsDoc(6, { userId: U4, title: "护眼LED台灯", category: "DAILY", condition: "LIKE_NEW", tradeMode: "SELL",
    price: 30, campus: "LONGQUAN", pickupPlace: "龙泉校区1号宿舍楼", tags: ["台灯", "宿舍"],
    description: "三档调光，可充电，搬宿舍带不走所以便宜出。",
    viewCount: I(18), collectCount: I(1), createdAt: daysAgo(7) }),
  goodsDoc(7, { userId: U1, title: "电热水壶 1.5L", category: "DAILY", condition: "WELL_USED", tradeMode: "SELL",
    price: 25, campus: "HANGKONG", pickupPlace: "航空港校区3号宿舍楼门口", tags: ["水壶", "小家电"],
    description: "烧水正常，壶身有正常使用痕迹，宿舍限电能用。",
    viewCount: I(11), collectCount: I(0), createdAt: daysAgo(6) }),
  goodsDoc(8, { userId: U3, title: "加厚瑜伽垫", category: "SPORTS", condition: "LIKE_NEW", tradeMode: "RENT",
    price: 0, deposit: 0, rent: 3, rentUnit: "DAY", campus: "HANGKONG", pickupPlace: "航空港校区体育馆门口", tags: ["瑜伽", "健身", "租赁"],
    description: "10mm 加厚防滑款，按天出租，免押金，用完擦干净归还即可。",
    viewCount: I(22), collectCount: I(3), createdAt: daysAgo(6) }),
  // 置换：exchangeFor 记录“想换什么”，用于置换撮合
  goodsDoc(9, { userId: U4, title: "羽毛球拍一对（含拍套）", category: "SPORTS", condition: "SLIGHT_WEAR", tradeMode: "EXCHANGE",
    price: 0, exchangeFor: "一副乒乓球拍或一个室外篮球", campus: "LONGQUAN", pickupPlace: "龙泉校区体育馆", tags: ["羽毛球", "球拍", "置换"],
    description: "两支一起出，只换不卖，想换一副乒乓球拍或者一个室外篮球。",
    viewCount: I(9), collectCount: I(0), createdAt: daysAgo(5) }),
  goodsDoc(10, { userId: U1, title: "斯伯丁篮球", category: "SPORTS", condition: "WELL_USED", tradeMode: "DONATE",
    price: 0, campus: "HANGKONG", pickupPlace: "航空港校区篮球场", tags: ["篮球", "免费赠送"],
    description: "打了一年多，气嘴正常，免费送给喜欢打球的同学。",
    viewCount: I(14), collectCount: I(0), createdAt: daysAgo(5), status: "COMPLETED", updatedAt: daysAgo(1) }),
  goodsDoc(11, { userId: U4, title: "冬季中长款羽绒服（M码）", category: "BEAUTY", condition: "LIKE_NEW", tradeMode: "SELL",
    price: 150, campus: "LONGQUAN", pickupPlace: "龙泉校区6号楼", tags: ["羽绒服", "冬装"],
    description: "去年双十一买的，只穿过两次，尺码不合适，M 码，可当面试试。",
    viewCount: I(31), collectCount: I(1), createdAt: daysAgo(4) }),
  goodsDoc(12, { userId: U3, title: "汉服齐胸襦裙一套", category: "BEAUTY", condition: "LIKE_NEW", tradeMode: "RENT",
    price: 0, deposit: 100, rent: 30, rentUnit: "DAY", campus: "HANGKONG", pickupPlace: "航空港校区5号宿舍楼", tags: ["汉服", "租赁", "演出"],
    description: "社团演出穿过一次，S 码，只租不卖，租金 30 元一天，押金 100 元。",
    viewCount: I(26), collectCount: I(0), createdAt: daysAgo(4) }),
  goodsDoc(13, { userId: U1, title: "宿舍可折叠小桌板", category: "FURNITURE", condition: "SLIGHT_WEAR", tradeMode: "SELL",
    price: 40, campus: "HANGKONG", pickupPlace: "航空港校区3号宿舍楼门口", tags: ["桌子", "宿舍", "折叠"],
    description: "放床上用的折叠桌，桌面有轻微划痕，不影响使用。",
    viewCount: I(13), collectCount: I(0), createdAt: daysAgo(3) }),
  goodsDoc(14, { userId: U3, title: "大号收纳箱两个", category: "FURNITURE", condition: "LIKE_NEW", tradeMode: "EXCHANGE",
    price: 0, exchangeFor: "一盆绿植或一个小风扇", campus: "HANGKONG", pickupPlace: "航空港校区5号宿舍楼门口", tags: ["收纳", "收纳箱", "置换"],
    description: "60L 大号收纳箱两个，带盖，想换一盆绿植或者一个小风扇。",
    viewCount: I(8), collectCount: I(0), createdAt: daysAgo(3) }),
  // 待审核：没有 auditedBy / auditedAt
  goodsDoc(15, { userId: U4, title: "便携小风扇 USB充电", category: "ELECTRONICS", condition: "WELL_USED", tradeMode: "SELL",
    price: 20, campus: "LONGQUAN", pickupPlace: "龙泉校区1号宿舍楼", tags: ["风扇", "夏天"],
    description: "三档风速，续航约 4 小时，提交审核中。",
    status: "PENDING", viewCount: I(3), collectCount: I(0), createdAt: hoursAgo(5) }),
  goodsDoc(16, { userId: U1, title: "考研英语词汇（乱序版）", category: "TEXTBOOK", condition: "BRAND_NEW", tradeMode: "SELL",
    price: 35, campus: "HANGKONG", pickupPlace: "航空港校区图书馆", tags: ["考研", "英语词汇"],
    description: "全新未拆封，多买了一本。",
    status: "COMPLETED", viewCount: I(40), collectCount: I(0), createdAt: daysAgo(15), updatedAt: daysAgo(2) }),
  goodsDoc(17, { userId: U3, title: "二手显示器 24寸 1080P", category: "ELECTRONICS", condition: "SLIGHT_WEAR", tradeMode: "SELL",
    price: 320, campus: "LONGQUAN", pickupPlace: "龙泉校区2号宿舍楼", tags: ["显示器", "数码", "24寸"],
    description: "ips 屏无坏点，带 HDMI 线，已约定明晚当面验货。",
    status: "RESERVED", viewCount: I(33), collectCount: I(0), createdAt: daysAgo(6), updatedAt: daysAgo(1) }),
  goodsDoc(18, { userId: U4, title: "旧行李箱 24寸", category: "FURNITURE", condition: "WELL_USED", tradeMode: "SELL",
    price: 45, campus: "LONGQUAN", pickupPlace: "龙泉校区1号宿舍楼", tags: ["行李箱"],
    description: "万向轮有一点响，已下架。",
    status: "OFFLINE", auditRemark: "发布者主动下架", viewCount: I(6), collectCount: I(0), createdAt: daysAgo(10), updatedAt: daysAgo(2) }),
  goodsDoc(19, { userId: U3, title: "滑板车（成人款）", category: "DAILY", condition: "LIKE_NEW", tradeMode: "SELL",
    price: 60, campus: "HANGKONG", pickupPlace: "航空港校区5号宿舍楼", tags: ["滑板车", "代步"],
    description: "可折叠，刹车灵敏，提交审核中。",
    status: "PENDING", viewCount: I(1), collectCount: I(0), createdAt: hoursAgo(2) }),
  // 正在出租中（对应预约 a3：RENT / IN_USE）
  goodsDoc(20, { userId: U3, title: "拍立得相机（租赁）", category: "ELECTRONICS", condition: "LIKE_NEW", tradeMode: "RENT",
    price: 0, deposit: 80, rent: 15, rentUnit: "DAY", campus: "HANGKONG", pickupPlace: "航空港校区5号宿舍楼门口", tags: ["拍立得", "相机", "租赁"],
    description: "富士 instax mini 11，含 10 张相纸，15 元一天，押金 80 元，归还时当面检查镜头。",
    status: "RESERVED", viewCount: I(24), collectCount: I(0), createdAt: daysAgo(4), updatedAt: daysAgo(1) }),
  // 审核驳回：命中敏感词库（违规电器“热得快”）
  goodsDoc(21, { userId: U4, title: "热得快 宿舍烧水神器", category: "DAILY", condition: "LIKE_NEW", tradeMode: "SELL",
    price: 15, campus: "LONGQUAN", pickupPlace: "龙泉校区6号楼", tags: ["烧水", "小家电"],
    description: "插电即热，宿舍也能用的烧水神器。",
    status: "REJECTED", auditRemark: "驳回：标题命中违规电器“热得快”，宿舍禁用",
    viewCount: I(0), collectCount: I(0), createdAt: daysAgo(2) }),
  goodsDoc(22, { userId: U3, title: "宿舍护眼台灯（充电款）", category: "DAILY", condition: "LIKE_NEW", tradeMode: "SELL",
    price: 35, campus: "HANGKONG", pickupPlace: "航空港校区5号宿舍楼", tags: ["台灯", "护眼", "宿舍"],
    description: "充一次电能用一周，三档色温，毕业带不走低价出。",
    status: "ON_SALE", viewCount: I(19), collectCount: I(2), createdAt: daysAgo(3) })
]);

// ---------------------------------------------------------------- 收藏（11 条，与 goods.collectCount 一致）
let colIdx = 0;
const collectAt = (userId, goodsNo, createdAt) => {
  const g = D.goods.findOne({ _id: oid(G(goodsNo)) }, { school: 1, campus: 1 });
  return {
    _id: oid("6780000000000000000000" + String(++colIdx).padStart(2, "0")),
    userId: oid(userId), goodsId: oid(G(goodsNo)), school: g.school, campus: g.campus, createdAt
  };
};
D.collect.insertMany([
  collectAt(U1, 5, daysAgo(3)),
  collectAt(U1, 8, daysAgo(2)),
  collectAt(U1, 11, daysAgo(4)),
  collectAt(U3, 5, daysAgo(4)),
  collectAt(U3, 6, daysAgo(3)),
  collectAt(U3, 8, daysAgo(4)),
  collectAt(U4, 4, daysAgo(5)),
  collectAt(U4, 8, daysAgo(4)),
  collectAt(U4, 22, daysAgo(1)),
  collectAt(U2, 4, daysAgo(1)),
  collectAt(U2, 22, daysAgo(1))
]);

// ---------------------------------------------------------------- 求购需求（4）
D.want_buy.insertMany([
  { _id: oid(W(1)), userId: oid(U2), description: "求购一台二手显示器，24 寸以上，能正常使用就行",
    keywords: ["显示器", "24寸", "电脑屏幕"], category: "ELECTRONICS", campus: "LONGQUAN", expectPrice: 300,
    status: "OPEN", matchedGoodsId: null, matchedAt: null, createdAt: daysAgo(1), updatedAt: daysAgo(1), closedAt: null },
  { _id: oid(W(2)), userId: oid(U3), description: "想收一辆能骑的二手自行车，带车锁",
    keywords: ["自行车", "单车", "代步"], category: "SPORTS", campus: "HANGKONG", expectPrice: 150,
    status: "OPEN", matchedGoodsId: null, matchedAt: null, createdAt: daysAgo(2), updatedAt: daysAgo(2), closedAt: null },
  // 已撮合：命中 G22（同类、同校区、价格 35 ≤ 期望 40），向求购人 U4 与卖家 U3 双向推送 notice
  { _id: oid(W(3)), userId: oid(U4), description: "求购一盏宿舍护眼台灯，可充电最好",
    keywords: ["台灯", "护眼", "宿舍"], category: "DAILY", campus: "HANGKONG", expectPrice: 40,
    status: "MATCHED", matchedGoodsId: oid(G(22)), matchedAt: daysAgo(1),
    createdAt: daysAgo(2), updatedAt: daysAgo(1), closedAt: null },
  // 撮合中且当前可命中：G2《线性代数》同类、同校区、SELL 价 15 ≤ 期望 20，关键词命中「线代 / 线性代数 / 教材」
  { _id: oid(W(4)), userId: oid(U1), description: "求购一本《线性代数》同济版教材，有少量笔记也行",
    keywords: ["线代", "线性代数", "教材"], category: "TEXTBOOK", campus: "HANGKONG", expectPrice: 20,
    status: "OPEN", matchedGoodsId: null, matchedAt: null, createdAt: daysAgo(1), updatedAt: daysAgo(1), closedAt: null }
].map((w) => Object.assign({ school: "成都信息工程大学" }, w)));

// ---------------------------------------------------------------- 用户行为（协同过滤数据源）
// APPOINT / COMPLETE 只记需求方（fromUserId），与 appoint 一一对应；VIEW 带 day 字段用于按天去重
let behIdx = 0;
const B = (userId, goodsNo, type, createdAt, extra) => {
  const g = goodsNo ? D.goods.findOne({ _id: oid(G(goodsNo)) }, { school: 1, campus: 1 }) : null;
  const u = D.user.findOne({ _id: oid(userId) }, { school: 1, campus: 1 });
  const doc = {
    _id: oid("6770000000000000000000" + String(++behIdx).padStart(2, "0")),
    userId: oid(userId),
    goodsId: goodsNo ? oid(G(goodsNo)) : null,
    type,
    category: null,
    refId: null,
    day: type === "VIEW" ? dayOf(createdAt) : null,
    school: g ? g.school : u.school,
    campus: g ? g.campus : u.campus,
    createdAt
  };
  return Object.assign(doc, extra || {});
};
D.behavior.insertMany([
  // 王小明 U1（a1 买家、a4 发起人）
  B(U1, 4, "VIEW", daysAgo(8)), B(U1, 5, "VIEW", daysAgo(6)), B(U1, 8, "VIEW", daysAgo(6)),
  B(U1, 11, "VIEW", daysAgo(5)), B(U1, 20, "VIEW", daysAgo(3)), B(U1, 17, "VIEW", daysAgo(1)),
  B(U1, 5, "COLLECT", daysAgo(3)), B(U1, 8, "COLLECT", daysAgo(2)), B(U1, 11, "COLLECT", daysAgo(4)),
  B(U1, 16, "APPOINT", daysAgo(3)), B(U1, 16, "COMPLETE", daysAgo(2)),
  B(U1, 9, "APPOINT", daysAgo(1)),
  B(U1, null, "WANT_BUY", daysAgo(1), { category: "TEXTBOOK", refId: oid(W(4)) }),
  // 李雷 U3（a1 卖家、a5 买家、W2 求购人）
  B(U3, 4, "VIEW", daysAgo(9)), B(U3, 17, "VIEW", daysAgo(6)), B(U3, 8, "VIEW", daysAgo(5)), B(U3, 16, "VIEW", daysAgo(4)),
  B(U3, 5, "COLLECT", daysAgo(4)), B(U3, 6, "COLLECT", daysAgo(3)), B(U3, 8, "COLLECT", daysAgo(4)),
  B(U3, 16, "APPOINT", daysAgo(3)), B(U3, 16, "COMPLETE", daysAgo(2)),
  B(U3, 10, "APPOINT", daysAgo(2)), B(U3, 10, "COMPLETE", daysAgo(1)),
  B(U3, null, "WANT_BUY", daysAgo(2), { category: "SPORTS", refId: oid(W(2)) }),
  // 韩梅梅 U4（a2、a3 发起人，W3 求购人）
  B(U4, 4, "VIEW", daysAgo(7)), B(U4, 8, "VIEW", daysAgo(6)), B(U4, 5, "VIEW", daysAgo(5)),
  B(U4, 20, "VIEW", daysAgo(4)), B(U4, 17, "VIEW", daysAgo(2)),
  B(U4, 4, "COLLECT", daysAgo(5)), B(U4, 8, "COLLECT", daysAgo(4)), B(U4, 22, "COLLECT", daysAgo(1)),
  B(U4, 20, "APPOINT", daysAgo(2)), B(U4, 17, "APPOINT", daysAgo(1)), B(U4, 13, "APPOINT", daysAgo(2)),
  B(U4, null, "WANT_BUY", daysAgo(2), { category: "DAILY", refId: oid(W(3)) }),
  // 李小红 U2（未实名，仅浏览、收藏、求购）
  B(U2, 4, "VIEW", daysAgo(2)), B(U2, 5, "VIEW", daysAgo(2)), B(U2, 17, "VIEW", daysAgo(1)), B(U2, 22, "VIEW", daysAgo(1)),
  B(U2, 4, "COLLECT", daysAgo(1)), B(U2, 22, "COLLECT", daysAgo(1)),
  B(U2, null, "WANT_BUY", daysAgo(1), { category: "ELECTRONICS", refId: oid(W(1)) })
]);

// ---------------------------------------------------------------- 预约（8 条，覆盖四种流转模式 + 服务预约 + 全部关键状态）
const snap = (title, price, extra) => Object.assign({
  title, cover: "", price, rent: null, rentUnit: null, deposit: 0
}, extra || {});

D.appoint.insertMany([
  // a1 售卖：已完成（双方已确认；评价截止 = 履约时间 + 7 天）
  { _id: oid(A(1)), fromUserId: oid(U3), toUserId: oid(U1), goodsId: oid(G(16)), serviceId: null, merchantId: null,
    lockGoodsIds: [oid(G(16))], campus: "HANGKONG",
    targetSnapshot: snap("考研英语词汇（乱序版）", 35),
    tradeMode: "SELL", appointTime: daysAgo(2), pickupPlace: "航空港校区图书馆", remark: "考研用书，书况很好",
    status: "COMPLETED", stage: null, fromConfirmed: true, toConfirmed: true,
    fromConfirmedAt: daysAgo(2), toConfirmedAt: daysAgo(2), fulfilledAt: daysAgo(2), evaluateDeadline: daysLater(5),
    deliveredAt: daysAgo(2), note: "当面验货无误，书况与描述一致",
    cancelReason: "", activeFlag: false, school: "成都信息工程大学", createdAt: daysAgo(3), updatedAt: daysAgo(2) },
  // a2 售卖：已确认、待履约（物品 17 已置 RESERVED，activeFlag=true 占用“有效预约”唯一名额）
  { _id: oid(A(2)), fromUserId: oid(U4), toUserId: oid(U3), goodsId: oid(G(17)), serviceId: null, merchantId: null,
    lockGoodsIds: [oid(G(17))], campus: "LONGQUAN",
    targetSnapshot: snap("二手显示器 24寸 1080P", 320),
    tradeMode: "SELL", appointTime: daysLater(1), pickupPlace: "龙泉校区2号宿舍楼", remark: "当面验货后付款",
    status: "CONFIRMED", stage: null, fromConfirmed: false, toConfirmed: false,
    cancelReason: "", activeFlag: true, school: "成都信息工程大学", createdAt: daysAgo(1), updatedAt: daysAgo(1) },
  // a3 租赁：已确认，双方已确认交付 → stage=IN_USE（使用中，等待归还确认，尚不能评价、物品仍 RESERVED）
  { _id: oid(A(3)), fromUserId: oid(U4), toUserId: oid(U3), goodsId: oid(G(20)), serviceId: null, merchantId: null,
    lockGoodsIds: [oid(G(20))], campus: "HANGKONG",
    targetSnapshot: snap("拍立得相机（租赁）", 0, { rent: 15, rentUnit: "DAY", deposit: 80 }),
    tradeMode: "RENT", appointTime: daysAgo(1), rentEndAt: daysLater(2), pickupPlace: "航空港校区5号宿舍楼门口",
    remark: "租 3 天，归还时当面检查镜头",
    status: "CONFIRMED", stage: "IN_USE", fromConfirmed: true, toConfirmed: true,
    fromConfirmedAt: daysAgo(1), toConfirmedAt: daysAgo(1), returnFromConfirmed: false, returnToConfirmed: false,
    deliveredAt: daysAgo(1), note: "已交付相机与充电线，押金线下收取 80 元",
    cancelReason: "", activeFlag: true, school: "成都信息工程大学", createdAt: daysAgo(2), updatedAt: daysAgo(1) },
  // a4 置换：待确认（PENDING 不占坑，activeFlag=false；确认后才按 lockGoodsIds 锁定物品；发起方提了一次改期，等待对方回应）
  { _id: oid(A(4)), fromUserId: oid(U1), toUserId: oid(U4), goodsId: oid(G(9)), serviceId: null, merchantId: null,
    lockGoodsIds: [oid(G(9))], campus: "LONGQUAN",
    exchangeSnapshot: { goodsId: null, title: "九成新红双喜乒乓球拍一对 + 乒乓球 6 个", cover: "" },
    targetSnapshot: snap("羽毛球拍一对（含拍套）", 0),
    tradeMode: "EXCHANGE", appointTime: daysLater(2), pickupPlace: "龙泉校区体育馆", remark: "用乒乓球拍一对交换",
    exchangeGoodsId: null, exchangeItemDesc: "九成新红双喜乒乓球拍一对 + 乒乓球 6 个", priceDiff: 0,
    status: "PENDING", stage: null, fromConfirmed: false, toConfirmed: false,
    reschedule: { proposedTime: daysLater(3), proposedPlace: "龙泉校区图书馆门口", proposedBy: oid(U1), status: "PENDING", proposedAt: hoursAgo(5), respondedAt: null },
    cancelReason: "", activeFlag: false, school: "成都信息工程大学", createdAt: daysAgo(1), updatedAt: hoursAgo(5) },
  // a5 捐赠：已完成，记录捐赠去向（受赠方即 fromUserId；仅需求方评价过，卖家尚未评价）
  { _id: oid(A(5)), fromUserId: oid(U3), toUserId: oid(U1), goodsId: oid(G(10)), serviceId: null, merchantId: null,
    lockGoodsIds: [oid(G(10))], campus: "HANGKONG",
    targetSnapshot: snap("斯伯丁篮球", 0),
    tradeMode: "DONATE", appointTime: daysAgo(1), pickupPlace: "航空港校区篮球场", remark: "",
    donateTo: "航空港校区篮球场公益球架（校篮球队训练用）",
    status: "COMPLETED", stage: null, fromConfirmed: true, toConfirmed: true,
    fromConfirmedAt: daysAgo(1), toConfirmedAt: daysAgo(1), fulfilledAt: daysAgo(1), evaluateDeadline: daysLater(6),
    deliveredAt: daysAgo(1), note: "已送达公益球架",
    cancelReason: "", activeFlag: false, school: "成都信息工程大学", createdAt: daysAgo(2), updatedAt: daysAgo(1) },
  // a6 服务预约：已完成（学生 U1 评价了服务商并计入店铺评分；服务商也评价了学生，不计入店铺评分）
  { _id: oid(A(6)), fromUserId: oid(U1), toUserId: oid(U_M1), goodsId: null, serviceId: oid(S(1)), merchantId: oid(M1),
    lockGoodsIds: [], campus: "HANGKONG",
    targetSnapshot: snap("大件行李搬运（校内）", 25),
    tradeMode: "SERVICE", appointTime: daysAgo(6), pickupPlace: "航空港校区3号宿舍楼", remark: "两个 24 寸行李箱 + 两个纸箱",
    status: "COMPLETED", stage: null, fromConfirmed: true, toConfirmed: true,
    fromConfirmedAt: daysAgo(5), toConfirmedAt: daysAgo(5), fulfilledAt: daysAgo(5), evaluateDeadline: daysLater(2),
    deliveredAt: daysAgo(5), note: "两个行李箱和两个纸箱已搬到新宿舍 4 楼",
    reply: "已安全送达新宿舍 4 楼，感谢选择拾光校园服务",
    cancelReason: "", activeFlag: false, school: "成都信息工程大学", createdAt: daysAgo(7), updatedAt: daysAgo(5) },
  // a7 服务预约：已完成（学生给了 4 星，服务商尚未评价学生）
  { _id: oid(A(7)), fromUserId: oid(U3), toUserId: oid(U_M1), goodsId: null, serviceId: oid(S(2)), merchantId: oid(M1),
    lockGoodsIds: [], campus: "HANGKONG",
    targetSnapshot: snap("宿舍衣物清洗（3 件起）", 15),
    tradeMode: "SERVICE", appointTime: daysAgo(3), pickupPlace: "航空港校区宿舍区", remark: "三件羽绒服",
    status: "COMPLETED", stage: null, fromConfirmed: true, toConfirmed: true,
    fromConfirmedAt: daysAgo(3), toConfirmedAt: daysAgo(3), fulfilledAt: daysAgo(3), evaluateDeadline: daysLater(4),
    deliveredAt: daysAgo(3), note: "三件羽绒服已清洗完成并送回",
    reply: "已清洗完成，衣物折叠打包送回",
    cancelReason: "", activeFlag: false, school: "成都信息工程大学", createdAt: daysAgo(4), updatedAt: daysAgo(3) },
  // a8 售卖：已取消（记录取消人、取消角色与取消时间；物品 13 保持 ON_SALE）
  { _id: oid(A(8)), fromUserId: oid(U4), toUserId: oid(U1), goodsId: oid(G(13)), serviceId: null, merchantId: null,
    lockGoodsIds: [oid(G(13))], campus: "HANGKONG",
    targetSnapshot: snap("宿舍可折叠小桌板", 40),
    tradeMode: "SELL", appointTime: daysAgo(1), pickupPlace: "航空港校区3号宿舍楼门口", remark: "",
    status: "CANCELLED", stage: null, fromConfirmed: false, toConfirmed: false,
    cancelReason: "临时有事，改天再约", cancelledBy: oid(U4), cancelledByRole: "FROM", cancelledAt: daysAgo(1),
    activeFlag: false, school: "成都信息工程大学", createdAt: daysAgo(2), updatedAt: daysAgo(1) }
]);

// ---------------------------------------------------------------- 评价（6 条）
// merchantId 只在“被评价方是服务商”时写入；merchant.avgScore = (5 + 4) / 2 = 4.5，evaluateCount = 2
D.evaluate.insertMany([
  { _id: oid(E(1)), appointId: oid(A(1)), fromUserId: oid(U3), toUserId: oid(U1), goodsId: oid(G(16)), serviceId: null, merchantId: null,
    score: I(5), content: "书很新，学长还送了笔记，交易很愉快！", images: [],
    reply: "不客气，祝你考研顺利！", replyAt: daysAgo(1), createdAt: daysAgo(1) },
  { _id: oid(E(2)), appointId: oid(A(1)), fromUserId: oid(U1), toUserId: oid(U3), goodsId: oid(G(16)), serviceId: null, merchantId: null,
    score: I(4), content: "按时赴约，很爽快。", images: [],
    reply: "", replyAt: null, createdAt: daysAgo(1) },
  { _id: oid(E(3)), appointId: oid(A(5)), fromUserId: oid(U3), toUserId: oid(U1), goodsId: oid(G(10)), serviceId: null, merchantId: null,
    score: I(5), content: "学长人很好，篮球免费送还帮忙送到球场！", images: [],
    reply: "", replyAt: null, createdAt: hoursAgo(20) },
  { _id: oid(E(4)), appointId: oid(A(6)), fromUserId: oid(U1), toUserId: oid(U_M1), goodsId: null, serviceId: oid(S(1)), merchantId: oid(M1),
    score: I(5), content: "师傅准时上门，搬运很小心，收费透明。", images: [],
    reply: "感谢好评，欢迎再次选择拾光校园服务！", replyAt: daysAgo(4), createdAt: daysAgo(5) },
  { _id: oid(E(5)), appointId: oid(A(6)), fromUserId: oid(U_M1), toUserId: oid(U1), goodsId: null, serviceId: oid(S(1)), merchantId: null,
    score: I(5), content: "同学沟通顺畅，物品提前打包好了，效率很高。", images: [],
    reply: "", replyAt: null, createdAt: daysAgo(5) },
  { _id: oid(E(6)), appointId: oid(A(7)), fromUserId: oid(U3), toUserId: oid(U_M1), goodsId: null, serviceId: oid(S(2)), merchantId: oid(M1),
    score: I(4), content: "洗得很干净，取送也准时，就是取件时间稍微晚了一点。", images: [],
    reply: "", replyAt: null, createdAt: daysAgo(2) }
].map((e) => Object.assign({ school: "成都信息工程大学", campus: "HANGKONG" }, e)));

// ---------------------------------------------------------------- 聊天记录（2 个会话，7 条）
const sessionU1U3 = [U1, U3].sort().join("_");
const sessionU1M1 = [U1, U_M1].sort().join("_");
let chatIdx = 0;
const CH = (sessionId, sender, receiver, content, read, createdAt, extra) => {
  const su = D.user.findOne({ _id: oid(sender) }, { school: 1, campus: 1 });
  return Object.assign({
    _id: oid("6790000000000000000000" + String(++chatIdx).padStart(2, "0")),
    sessionId, participants: [oid(sender), oid(receiver)],
    senderId: oid(sender), receiverId: oid(receiver),
    content, msgType: "TEXT", read, school: su.school, campus: su.campus, createdAt
  }, extra || {});
};

D.chat_record.insertMany([
  CH(sessionU1U3, U3, U1, "学长你好，考研词汇书还在吗？", true, hoursAgo(74)),
  CH(sessionU1U3, U1, U3, "在的，全新未拆封，多买了一本。", true, hoursAgo(73)),
  CH(sessionU1U3, U3, U1, "太好了，明天下午去航空港校区图书馆拿可以吗？", true, hoursAgo(72)),
  CH(sessionU1U3, U1, U3, "可以，明天下午三点图书馆一楼见。", true, hoursAgo(72)),
  CH(sessionU1M1, U1, U_M1, "你好，两个 24 寸行李箱加两个纸箱，从 3 号楼搬到东门，多少钱？", true, daysAgo(7)),
  CH(sessionU1M1, U_M1, U1, "校内 3 公里内 25 元，明天下午两点可以上门。", true, daysAgo(7)),
  // 图片消息示例：content 存相对路径
  CH(sessionU1M1, U1, U_M1, "/uploads/chat/20261219-luggage.jpg", false, daysAgo(6), { msgType: "IMAGE" })
]);

// ---------------------------------------------------------------- 站内消息（只存个人消息；公告在 announcement）
D.notice.insertMany([
  { _id: oid("67a000000000000000000001"), userId: oid(U1), type: "APPOINT", title: "新的预约",
    content: "你发布的《考研英语词汇（乱序版）》收到了一条预约，请及时确认",
    bizType: "APPOINT", bizId: oid(A(1)), read: true, createdAt: daysAgo(3) },
  { _id: oid("67a000000000000000000002"), userId: oid(U1), type: "EVALUATE", title: "收到新的评价",
    content: "李雷 给了你 5 星评价：书很新，学长还送了笔记，交易很愉快！",
    bizType: "EVALUATE", bizId: oid(E(1)), read: false, createdAt: daysAgo(1) },
  { _id: oid("67a000000000000000000003"), userId: oid(U3), type: "APPOINT", title: "预约已确认",
    content: "《二手显示器 24寸 1080P》的预约已确认，请按约定时间当面交易",
    bizType: "APPOINT", bizId: oid(A(2)), read: false, createdAt: daysAgo(1) },
  { _id: oid("67a000000000000000000004"), userId: oid(U4), type: "APPOINT", title: "新的预约",
    content: "你发布的《羽毛球拍一对（含拍套）》收到了一条置换预约，对方提供：九成新红双喜乒乓球拍一对 + 乒乓球 6 个",
    bizType: "APPOINT", bizId: oid(A(4)), read: false, createdAt: daysAgo(1) },
  { _id: oid("67a000000000000000000005"), userId: oid(U4), type: "MATCH", title: "求购有匹配啦",
    content: "你求购的「台灯」匹配到 1 件在售闲置《宿舍护眼台灯（充电款）》，快去看看吧",
    bizType: "WANT_BUY", bizId: oid(W(3)), read: false, createdAt: daysAgo(1) },
  { _id: oid("67a000000000000000000006"), userId: oid(U3), type: "MATCH", title: "有同学求购你的物品",
    content: "有同学求购「护眼台灯」，你发布的《宿舍护眼台灯（充电款）》符合条件，快去看看吧",
    bizType: "GOODS", bizId: oid(G(22)), read: false, createdAt: daysAgo(1) },
  { _id: oid("67a000000000000000000007"), userId: oid(U4), type: "APPOINT", title: "预约已取消",
    content: "《宿舍可折叠小桌板》的预约已取消，原因：临时有事，改天再约",
    bizType: "APPOINT", bizId: oid(A(8)), read: true, createdAt: daysAgo(1) },
  { _id: oid("67a000000000000000000008"), userId: oid(U4), type: "SYSTEM", title: "租赁归还提醒",
    content: "你租用的《拍立得相机（租赁）》将于 2 天后到期，请在归还时间前与对方完成归还确认。",
    read: false, createdAt: hoursAgo(10) },
  { _id: oid("67a000000000000000000009"), userId: oid(U1), type: "APPOINT", title: "新的预约",
    content: "你发布的《斯伯丁篮球》收到了一条捐赠预约，请及时确认",
    bizType: "APPOINT", bizId: oid(A(5)), read: true, createdAt: daysAgo(2) }
].map((n) => {
  const u = D.user.findOne({ _id: n.userId }, { school: 1, campus: 1 });
  return Object.assign({ school: u.school, campus: u.campus }, n);
}));

// ---------------------------------------------------------------- 服务商（2）与服务项目（4）
D.merchant.insertMany([
  { _id: oid(M1), userId: oid(U_M1), name: "拾光校园服务", contact: "微信 shiguang-service",
    licenseImage: "/uploads/license/shiguang.jpg", serviceScope: "大件搬运 / 手机维修 / 衣物清洗 / 旧物回收",
    description: "由本校勤工助学团队运营，价格透明，支持校内上门。",
    campus: "HANGKONG", school: "成都信息工程大学", status: "APPROVED", adminRemark: "",
    reviewedBy: oid(U_ADMIN), reviewedAt: daysAgo(29),
    avgScore: 4.5, evaluateCount: I(2), createdAt: daysAgo(30), updatedAt: daysAgo(7) },
  { _id: oid(M2), userId: oid(U_M2), name: "校园快修站", contact: "电话 13900000003",
    licenseImage: "/uploads/license/kuaixiu.jpg", serviceScope: "电脑清灰 / 手机换屏 / 小家电维修",
    description: "龙泉校区门口快修点，立等可取。",
    campus: "LONGQUAN", school: "成都信息工程大学", status: "PENDING", adminRemark: "",
    avgScore: 0, evaluateCount: I(0), createdAt: daysAgo(1), updatedAt: daysAgo(1) }
]);

D.service_item.insertMany([
  { _id: oid(S(1)), merchantId: oid(M1), category: "MOVING", name: "大件行李搬运（校内）",
    description: "毕业季 / 换宿舍大件行李搬运，航空港校区内 3 公里，含上下楼。", price: 25,
    location: "航空港校区各宿舍楼", campus: "HANGKONG", school: "成都信息工程大学", status: "ON", forcedOff: false, offlineReason: "",
    createdAt: daysAgo(28), updatedAt: daysAgo(28) },
  { _id: oid(S(2)), merchantId: oid(M1), category: "CLEANING", name: "宿舍衣物清洗（3 件起）",
    description: "上门取送，48 小时内送回，羽绒服、大衣均可。", price: 15,
    location: "航空港校区宿舍区", campus: "HANGKONG", school: "成都信息工程大学", status: "ON", forcedOff: false, offlineReason: "",
    createdAt: daysAgo(27), updatedAt: daysAgo(27) },
  { _id: oid(S(3)), merchantId: oid(M1), category: "RECYCLE", name: "旧物回收（按件估价）",
    description: "书籍、纸箱、旧衣物上门回收，现场估价。", price: 10,
    location: "航空港校区", campus: "HANGKONG", school: "成都信息工程大学", status: "ON", forcedOff: false, offlineReason: "",
    createdAt: daysAgo(26), updatedAt: daysAgo(26) },
  { _id: oid(S(4)), merchantId: oid(M1), category: "REPAIR", name: "手机屏幕更换",
    description: "原装品质屏幕，现场更换约 30 分钟，先检测后报价。", price: 129,
    location: "航空港校区商业街 12 号", campus: "HANGKONG", school: "成都信息工程大学", status: "ON", forcedOff: false, offlineReason: "",
    createdAt: daysAgo(25), updatedAt: daysAgo(25) }
]);

// ---------------------------------------------------------------- 举报（2）
D.report.insertMany([
  // 待处理：举报 G21（审核已驳回的违规电器），targetSnapshot 固化证据
  { _id: oid("67b000000000000000000001"), reporterId: oid(U3), targetType: "GOODS", targetId: oid(G(21)),
    targetOwnerId: oid(U4), targetName: "热得快 宿舍烧水神器",
    targetSnapshot: { title: "热得快 宿舍烧水神器", excerpt: "插电即热，宿舍也能用的烧水神器。", image: "" },
    category: "PROHIBITED", description: "卖家发布宿舍违规电器，标题和描述都在宣传“热得快”。",
    evidenceImages: ["/uploads/report/heat1.jpg"], status: "PENDING",
    handlerId: null, handleResult: "", punishAction: null, handledAt: null,
    school: "成都信息工程大学", campus: "HANGKONG", createdAt: hoursAgo(6) },
  // 已驳回（举报不成立）
  { _id: oid("67b000000000000000000002"), reporterId: oid(U2), targetType: "USER", targetId: oid(U3),
    targetOwnerId: oid(U3), targetName: "李雷",
    targetSnapshot: { title: "李雷", excerpt: "聊天中认为对方言语不当", image: "" },
    category: "ABUSE", description: "与卖家沟通时感觉对方态度不好，疑似辱骂。",
    evidenceImages: [], status: "DISMISSED",
    handlerId: oid(U_ADMIN), handleResult: "经核查双方聊天记录，未发现辱骂或骚扰行为，举报不成立。",
    punishAction: "NONE", handledAt: daysAgo(2), school: "成都信息工程大学", campus: "LONGQUAN", createdAt: daysAgo(3) }
]);

// ---------------------------------------------------------------- 平台公告（2，其中 1 条已撤回）
D.announcement.insertMany([
  { _id: oid("67c000000000000000000001"), title: "拾序平台试运行公告",
    content: "拾序校园闲置流转平台开始试运行，欢迎同学们发布闲置、预约流转。平台只做信息撮合与预约留痕，不介入资金交易。",
    status: "PUBLISHED", publisherId: oid(U_ADMIN), withdrawnBy: null, withdrawnAt: null, createdAt: daysAgo(2) },
  { _id: oid("67c000000000000000000002"), title: "期末闲置流转专场（已撤回）",
    content: "原定本周六在图书馆前广场举办的期末闲置流转专场因场地调整取消，具体时间另行通知。",
    status: "WITHDRAWN", publisherId: oid(U_ADMIN), withdrawnBy: oid(U_ADMIN), withdrawnAt: daysAgo(1), createdAt: daysAgo(3) }
]);

// ---------------------------------------------------------------- 管理员操作日志（13，只追加）
let logIdx = 0;
const LOG = (action, targetType, targetId, detail, createdAt) => ({
  _id: oid("67d0000000000000000000" + String(++logIdx).padStart(2, "0")),
  adminId: oid(U_ADMIN), action, targetType, targetId: targetId ? oid(targetId) : null, detail, createdAt
});
D.oper_log.insertMany([
  LOG("AUDIT_MERCHANT", "MERCHANT", M1, "入驻资质审核通过，开通服务商后台权限", daysAgo(29)),
  LOG("AUDIT_REALNAME", "USER", U1, "实名认证审核通过：计算机学院 2023010101", daysAgo(25)),
  LOG("AUDIT_REALNAME", "USER", U3, "实名认证审核通过：经济管理学院 2023010102", daysAgo(20)),
  LOG("AUDIT_REALNAME", "USER", U4, "实名认证审核通过：外国语学院 2023010103", daysAgo(18)),
  LOG("AUDIT_GOODS", "GOODS", G(16), "审核通过，物品上架", daysAgo(14)),
  LOG("SUSPEND_MERCHANT", "MERCHANT", M1, "用户投诉乱收费，停业整顿 3 天，名下服务项目已暂停展示", daysAgo(10)),
  LOG("RESTORE_MERCHANT", "MERCHANT", M1, "整改完成，恢复营业", daysAgo(7)),
  LOG("PUBLISH_ANNOUNCEMENT", "ANNOUNCEMENT", "67c000000000000000000001", "发布平台试运行公告", daysAgo(2)),
  LOG("AUDIT_GOODS", "GOODS", G(21), "驳回：标题命中违规电器“热得快”", daysAgo(2)),
  LOG("HANDLE_REPORT", "REPORT", "67b000000000000000000002", "举报不成立，驳回并回执举报人", daysAgo(2)),
  LOG("WITHDRAW_ANNOUNCEMENT", "ANNOUNCEMENT", "67c000000000000000000002", "撤回期末闲置流转专场通知", daysAgo(1)),
  LOG("REFRESH_CACHE", "SYSTEM", null, "清理首页推荐与热门列表缓存", daysAgo(1)),
  LOG("BACKUP_DATA", "SYSTEM", null, "mongodump 全量备份 shixu 库到 backup/20261226", daysAgo(1))
]);

// ---------------------------------------------------------------- 登录日志（7，TTL 180 天）
D.login_log.insertMany([
  { _id: oid("67e000000000000000000001"), userId: oid(U1), phone: "13800000001", success: true, failReason: null,
    ip: "10.12.3.21", userAgent: "Chrome/131 Windows", createdAt: daysAgo(4) },
  { _id: oid("67e000000000000000000002"), userId: oid(U2), phone: "13800000002", success: false, failReason: "LOGIN_FAILED",
    ip: "10.12.5.8", userAgent: "Edge/131 Windows", createdAt: daysAgo(3) },
  { _id: oid("67e000000000000000000003"), userId: oid(U3), phone: "13800000003", success: true, failReason: null,
    ip: "10.12.3.44", userAgent: "Chrome/131 Windows", createdAt: daysAgo(1) },
  { _id: oid("67e000000000000000000004"), userId: oid(U4), phone: "13800000004", success: true, failReason: null,
    ip: "10.12.6.17", userAgent: "Chrome/131 Android", createdAt: daysAgo(1) },
  { _id: oid("67e000000000000000000005"), userId: oid(U_M1), phone: "13900000002", success: true, failReason: null,
    ip: "10.12.3.90", userAgent: "Edge/131 Windows", createdAt: daysAgo(1) },
  { _id: oid("67e000000000000000000006"), userId: oid(U1), phone: "13800000001", success: true, failReason: null,
    ip: "10.12.3.21", userAgent: "Chrome/131 Windows", createdAt: hoursAgo(3) },
  { _id: oid("67e000000000000000000007"), userId: oid(U_ADMIN), phone: "13900000001", success: true, failReason: null,
    ip: "10.12.1.2", userAgent: "Chrome/131 Windows", createdAt: hoursAgo(2) }
]);

// ---------------------------------------------------------------- 敏感词库（发布内容初筛）
let wordIdx = 0;
const WORD = (word, category) => ({
  _id: oid("67f0000000000000000000" + String(++wordIdx).padStart(2, "0")),
  word, category, enabled: true, createdBy: oid(U_ADMIN), createdAt: daysAgo(30)
});
D.sensitive_word.insertMany([
  WORD("热得快", "APPLIANCE"),
  WORD("电热毯", "APPLIANCE"),
  WORD("电磁炉", "APPLIANCE"),
  WORD("管制刀具", "PROHIBITED_ITEM"),
  WORD("仿真枪", "PROHIBITED_ITEM"),
  WORD("代考", "INFRINGEMENT"),
  WORD("刷单", "AD"),
  WORD("加微信返现", "AD")
]);

// ---------------------------------------------------------------- 输出统计
const summary = COLS.map((c) => c + "=" + D.getCollection(c).countDocuments()).join(" ");
print("seed done: " + summary);
