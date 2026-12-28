# 拾序——查询语句示例（mongosh）

> 依赖：先执行 `init.js` 与 `seed.js`，再连接 `shixu` 库执行。固定 `_id` 与 `seed.js` 一致；带“期望”注释的是当前测试数据的预期结果，答辩演示可直接粘贴。
> 用法：`mongosh "mongodb://127.0.0.1:27017/shixu"` 进入交互终端后，先执行下面的“固定 ID”，再按小节粘贴；同一小节内可以连续执行。
> 注意：真实接口里关键词来自用户输入，必须像后端一样先做字面量转义（`Pattern.quote`）再构造 `$regex`；下面的示例词为固定字面量。涉及“当前时间”的查询结果会随执行日期变化。

```js
// 常用固定 ID（与 seed.js 一致）
const U1 = ObjectId("670000000000000000000001");   // 王小明：已实名学生，航空港校区
const U2 = ObjectId("670000000000000000000002");   // 李小红：未实名学生，龙泉校区
const ADMIN = ObjectId("670000000000000000000003"); // 管理员
const U3 = ObjectId("670000000000000000000005");   // 李雷：已实名学生，航空港校区
const U4 = ObjectId("670000000000000000000006");   // 韩梅梅：已实名学生，龙泉校区
const M1 = ObjectId("675000000000000000000001");   // 拾光校园服务（APPROVED）
const M2 = ObjectId("675000000000000000000002");   // 校园快修站（PENDING）
const G = (n) => ObjectId("6710000000000000000000" + String(n).padStart(2, "0"));
const A = (n) => ObjectId("6720000000000000000000" + String(n).padStart(2, "0"));
const E = (n) => ObjectId("6730000000000000000000" + String(n).padStart(2, "0"));
const W = (n) => ObjectId("6740000000000000000000" + String(n).padStart(2, "0"));
const S = (n) => ObjectId("6760000000000000000000" + String(n).padStart(2, "0"));
```

## 1. 闲置浏览与检索

```js
// 1.1 在售列表：航空港校区 · 生活用品 · 最新发布（第 1 页，每页 12 条）
// 走 idx_status_campus_category；期望 2 条：宿舍护眼台灯（充电款）、电热水壶 1.5L
db.goods.find({ status: "ON_SALE", campus: "HANGKONG", category: "DAILY" })
  .sort({ createdAt: -1 }).skip(0).limit(12)
  .projection({ title: 1, building: 1, tradeMode: 1, price: 1, deposit: 1, rent: 1, rentUnit: 1, collectCount: 1, viewCount: 1 });

// 1.2 关键词检索：名称或标签包含「考研」，按最新发布排序
// 期望 1 条：《高等数学（第七版）上册》
db.goods.find({
  status: "ON_SALE",
  $or: [{ title: { $regex: "考研", $options: "i" } }, { tags: { $regex: "考研", $options: "i" } }]
}).sort({ createdAt: -1 }).limit(10)
  .projection({ title: 1, tags: 1, tradeMode: 1, price: 1, deposit: 1 });

// 1.3 价格区间筛选（只比较售卖价 price，租赁押金 deposit 不参与）+ 价格升序
// 期望 5 条：25、25、30、35、40 元
db.goods.find({ status: "ON_SALE", tradeMode: "SELL", price: { $gte: 20, $lte: 100 } })
  .sort({ price: 1 }).projection({ title: 1, price: 1, tags: 1 });

// 1.4 按楼栋筛选：航空港校区 · 3号楼（只匹配发布者公开了楼栋的物品，building 为 null 的不参与）
// 走 idx_status_campus_building；期望 4 条
db.goods.find({ status: "ON_SALE", campus: "HANGKONG", building: "3号楼" })
  .sort({ createdAt: -1 }).projection({ title: 1, building: 1, pickupPlace: 1 });

// 1.5 按流转方式筛选：租赁（RENT 时 price=0，展示用 deposit 押金 / rent 租金 / rentUnit 周期）
// 期望 3 条：汉服齐胸襦裙一套、加厚瑜伽垫、降噪蓝牙耳机
db.goods.find({ status: "ON_SALE", tradeMode: "RENT" })
  .projection({ title: 1, price: 1, deposit: 1, rent: 1, rentUnit: 1 });

// 1.6 热度排序：收藏数优先、浏览数次之（Top 5）
// 走 idx_status_hot；期望第一名为加厚瑜伽垫（收藏 3）
db.goods.find({ status: "ON_SALE" }).sort({ collectCount: -1, viewCount: -1 }).limit(5)
  .projection({ title: 1, collectCount: 1, viewCount: 1 });

// 1.7 物品详情 + 卖家公开信息（脱敏由接口层完成，这里不取手机号、学号）
const g = db.goods.findOne({ _id: G(5) });
printjson(db.user.findOne({ _id: g.userId },
  { nickname: 1, avatar: 1, campus: 1, creditScore: 1, realNameStatus: 1 }));

// 1.8 物品收到的评价（G16 已完成，双方各评了一条）
db.evaluate.find({ goodsId: G(16) }).sort({ createdAt: -1 })
  .projection({ fromUserId: 1, toUserId: 1, score: 1, content: 1, reply: 1, replyAt: 1, createdAt: 1 });

// 1.9 我的收藏（U1 收藏了 3 件物品，带物品当前状态，已下架/完成的显示为已失效）
db.collect.aggregate([
  { $match: { userId: U1 } },
  { $lookup: { from: "goods", localField: "goodsId", foreignField: "_id", as: "g" } },
  { $unwind: "$g" },
  { $project: { title: "$g.title", goodsStatus: "$g.status", tradeMode: "$g.tradeMode", price: "$g.price", createdAt: 1 } },
  { $sort: { createdAt: -1 } }
]);

// 1.10 我的发布（U1），可按状态过滤
db.goods.find({ userId: U1, status: { $in: ["ON_SALE", "PENDING", "RESERVED"] } })
  .sort({ createdAt: -1 }).projection({ title: 1, status: 1, tradeMode: 1, price: 1, createdAt: 1 });
```

## 2. 求购撮合

```js
// 2.1 撮合候选（以 W4 求购《线性代数》为例）：同学校、在售 + SELL + 分类相同 + 校区相同 + 价格 ≤ 期望价 + 关键词命中名称或标签
const wb = db.want_buy.findOne({ _id: W(4) });
const kwRegex = wb.keywords.join("|");
db.goods.find({
  status: "ON_SALE",
  tradeMode: "SELL",
  school: wb.school,
  category: wb.category,
  campus: wb.campus,
  price: { $lte: wb.expectPrice },
  $or: [{ title: { $regex: kwRegex } }, { tags: { $regex: kwRegex } }]
}).projection({ title: 1, price: 1, campus: 1, tags: 1 });
// 期望命中：G2《线性代数》同济第六版（15 元）

// 2.2 已撮合记录：W3 → G22（带回写字段 matchedGoodsId / matchedAt）
db.want_buy.findOne({ _id: W(3) }, { keywords: 1, status: 1, matchedGoodsId: 1, matchedAt: 1 });
db.goods.findOne({ _id: G(22) }, { title: 1, price: 1, status: 1, campus: 1 });

// 2.3 当前仍在撮合的求购（3 条）与已推送的 MATCH 通知（2 条）
db.want_buy.find({ status: "OPEN" }).sort({ createdAt: -1 })
  .projection({ description: 1, keywords: 1, category: 1, campus: 1, expectPrice: 1 });
db.notice.find({ type: "MATCH" }).sort({ createdAt: -1 })
  .projection({ userId: 1, title: 1, bizType: 1, bizId: 1, school: 1, campus: 1 });

// 2.4 求购行为与求购需求的对应（WANT_BUY 行为 goodsId 为空、refId 指向 want_buy）
db.behavior.find({ type: "WANT_BUY" })
  .projection({ userId: 1, category: 1, refId: 1, school: 1, campus: 1 });

// 2.5 命中后的回写与双向通知（正式逻辑放在服务层；以下仅展示写入内容，验收时不要执行）
// const buyer = db.want_buy.findOne({ _id: W(4) }, { userId: 1, school: 1, campus: 1 });
// const sellGoods = db.goods.findOne({ _id: G(2) }, { userId: 1, title: 1, school: 1, campus: 1 });
// db.want_buy.updateOne({ _id: W(4), status: "OPEN" },
//   { $set: { status: "MATCHED", matchedGoodsId: G(2), matchedAt: new Date(), updatedAt: new Date() } });
// db.notice.insertMany([
//   { userId: buyer.userId, type: "MATCH", title: "求购有匹配啦", content: "你求购的「线性代数」匹配到 1 件在售闲置",
//     bizType: "WANT_BUY", bizId: W(4), read: false, school: buyer.school, campus: buyer.campus, createdAt: new Date() },
//   { userId: sellGoods.userId, type: "MATCH", title: "有同学求购你的物品", content: "有同学求购你发布的《线性代数》",
//     bizType: "GOODS", bizId: G(2), read: false, school: sellGoods.school, campus: sellGoods.campus, createdAt: new Date() }
// ]);
```

## 3. 发布、审核与内容初筛

```js
// 3.1 待审核物品队列（按提交先后；期望 2 条）
db.goods.find({ status: "PENDING" }).sort({ createdAt: 1 })
  .projection({ title: 1, userId: 1, category: 1, tradeMode: 1, building: 1, createdAt: 1 });

// 3.2 审核驳回示例：G21「热得快」命中敏感词直接驳回，带审核人、审核时间与驳回原因
db.goods.findOne({ _id: G(21) }, { title: 1, status: 1, auditRemark: 1, auditedBy: 1, auditedAt: 1 });

// 3.3 敏感词初筛：模拟发布文本命中哪些启用词（词库规模小，可直接内存过滤）
const text = "热得快 宿舍烧水神器 插电即热";
db.sensitive_word.find({ enabled: true }).toArray().filter((w) => text.includes(w.word)).map((w) => w.word);
// 期望：["热得快"]

// 3.4 待审核实名队列（期望 1 条：赵敏）
db.user.find({ realNameStatus: "PENDING" }).sort({ updatedAt: 1 })
  .projection({ nickname: 1, studentNo: 1, realName: 1, college: 1, campus: 1, building: 1 });

// 3.5 待审核入驻服务商队列（期望 1 条：校园快修站）
db.merchant.find({ status: "PENDING" }).sort({ createdAt: 1 })
  .projection({ name: 1, serviceScope: 1, campus: 1, createdAt: 1 });

// 3.6 学号 / 邮箱唯一性（部分唯一索引；未实名的用户不写 studentNo，不占位）
// 期望：学号 4 条；邮箱 0 条（未绑定邮箱存 null 或不写，校验器禁止空串）
db.user.find({ studentNo: { $type: "string" } }).projection({ nickname: 1, studentNo: 1 });
db.user.find({ email: { $gt: "" } }).projection({ nickname: 1, email: 1 });

// 3.7 管理端首页待办计数
printjson({
  pendingGoods: db.goods.countDocuments({ status: "PENDING" }),
  pendingRealName: db.user.countDocuments({ realNameStatus: "PENDING" }),
  pendingMerchant: db.merchant.countDocuments({ status: "PENDING" }),
  pendingReport: db.report.countDocuments({ status: "PENDING" })
});
// 期望：{ pendingGoods: 2, pendingRealName: 1, pendingMerchant: 1, pendingReport: 1 }
```

## 4. 预约与履约（方案 B：PENDING 不占坑，确认才锁定）

```js
// 4.1 我的预约（我发起的 / 我收到的）
db.appoint.find({ fromUserId: U4 }).sort({ createdAt: -1 }).projection({
  goodsId: 1, serviceId: 1, tradeMode: 1, status: 1, activeFlag: 1, campus: 1,
  lockGoodsIds: 1, stage: 1, appointTime: 1, rentEndAt: 1
});
db.appoint.find({ toUserId: U3 }).sort({ createdAt: -1 }).projection({
  goodsId: 1, tradeMode: 1, status: 1, activeFlag: 1, campus: 1, lockGoodsIds: 1, stage: 1, appointTime: 1
});

// 4.2 有效预约唯一性校验（方案 B）：
// (1) 只有 CONFIRMED 才是 activeFlag=true（期望 0）
db.appoint.countDocuments({ activeFlag: true, status: { $ne: "CONFIRMED" } });
// (2) 同一物品（置换时含双方物品）被 activeFlag=true 的预约占用次数应 ≤ 1（期望结果为空）
db.appoint.aggregate([
  { $match: { activeFlag: true } },
  { $unwind: "$lockGoodsIds" },
  { $group: { _id: "$lockGoodsIds", activeCount: { $sum: 1 } } },
  { $match: { activeCount: { $gt: 1 } } }
]);

// 4.3 待确认申请不占坑：PENDING 的 activeFlag=false，同一物品可以同时有多条申请
// 期望：a4 是 G9 的 PENDING（activeFlag=false）；G9 的当前状态仍为 ON_SALE
db.appoint.find({ status: "PENDING" }).projection({
  goodsId: 1, tradeMode: 1, activeFlag: 1, lockGoodsIds: 1, campus: 1, fromUserId: 1
});
db.goods.findOne({ _id: G(9) }, { title: 1, status: 1 });

// 4.4 有效预约与物品状态对应：CONFIRMED 且 activeFlag=true 的每个锁定物品都应为 RESERVED
// (1) 异常清单（期望为空）
db.appoint.aggregate([
  { $match: { status: "CONFIRMED", activeFlag: true } },
  { $unwind: "$lockGoodsIds" },
  { $lookup: { from: "goods", localField: "lockGoodsIds", foreignField: "_id", as: "g" } },
  { $unwind: "$g" },
  { $match: { "g.status": { $ne: "RESERVED" } } },
  { $project: { appointId: "$_id", goodsTitle: "$g.title", goodsStatus: "$g.status", tradeMode: 1, stage: 1 } }
]);
// (2) 当前有效占用（期望 2 条：a2 → G17、a3 → G20，均为 RESERVED）
db.appoint.aggregate([
  { $match: { status: "CONFIRMED", activeFlag: true } },
  { $unwind: "$lockGoodsIds" },
  { $lookup: { from: "goods", localField: "lockGoodsIds", foreignField: "_id", as: "g" } },
  { $unwind: "$g" },
  { $project: { appointId: "$_id", tradeMode: 1, stage: 1, goodsTitle: "$g.title", goodsStatus: "$g.status" } }
]);

// 4.5 租赁两阶段：使用中的租赁（已确认交付、尚未归还；预约仍是 CONFIRMED、stage=IN_USE、不开放评价）
// 期望：a3（拍立得相机）
db.appoint.find({ tradeMode: "RENT" }).projection({
  status: 1, stage: 1, activeFlag: 1, lockGoodsIds: 1, appointTime: 1, rentEndAt: 1,
  "targetSnapshot.rent": 1, "targetSnapshot.rentUnit": 1, "targetSnapshot.deposit": 1,
  fromConfirmed: 1, toConfirmed: 1, returnFromConfirmed: 1, returnToConfirmed: 1,
  returnedAt: 1, fulfilledAt: 1, evaluateDeadline: 1
});

// 4.6 租赁到期与待归还提醒：使用中/待归还，且约定归还时间在 24 小时内
db.appoint.find({ tradeMode: "RENT", status: "CONFIRMED", stage: { $in: ["IN_USE", "RETURNING"] },
  rentEndAt: { $lte: new Date(Date.now() + 24 * 3600 * 1000) } })
  .projection({ goodsId: 1, rentEndAt: 1, stage: 1, lockGoodsIds: 1 });

// 4.7 置换 / 捐赠办理记录：查看双方物品、置换物快照、差额、去向
// 期望：a4（EXCHANGE / PENDING，exchangeSnapshot 为乒乓球拍）、a5（DONATE / COMPLETED）
db.appoint.find({ tradeMode: { $in: ["EXCHANGE", "DONATE"] } }).projection({
  tradeMode: 1, status: 1, activeFlag: 1, goodsId: 1, exchangeGoodsId: 1, exchangeSnapshot: 1,
  exchangeItemDesc: 1, priceDiff: 1, donateTo: 1, lockGoodsIds: 1, remark: 1
});

// 4.8 改期记录：发生过改期的预约保留原始约定时间与最近一次提议
db.appoint.find({ "reschedule.proposedTime": { $exists: true } })
  .projection({ appointTime: 1, originalAppointTime: 1, reschedule: 1 });

// 4.9 取消 / 拒绝留痕：区分发起方取消、接收方拒绝、系统超时、管理员强制
db.appoint.find({ status: { $in: ["CANCELLED", "EXPIRED"] } })
  .projection({ status: 1, cancelReason: 1, cancelledBy: 1, cancelledByRole: 1, cancelledAt: 1, activeFlag: 1 });

// 4.10 超时失效扫描（业务层惰性判定用；PENDING 过期只改预约，不动物品）
const now = new Date();
db.appoint.find({ status: "PENDING", appointTime: { $lt: now } })
  .projection({ _id: 1, tradeMode: 1, appointTime: 1, activeFlag: 1, lockGoodsIds: 1 });
db.appoint.find({
  status: "CONFIRMED",
  appointTime: { $lt: new Date(now.getTime() - 24 * 3600 * 1000) },
  $or: [{ tradeMode: { $ne: "RENT" } }, { stage: "HANDOVER" }]
}).projection({ _id: 1, tradeMode: 1, stage: 1, appointTime: 1, lockGoodsIds: 1 });
```

## 5. 评价、信用与口碑

```js
// 5.1 评价时限：已完成且在 7 天评价期内的预约（可评价） / 已过期的预约（不可再评）
db.appoint.find({ status: "COMPLETED" }).sort({ evaluateDeadline: 1 })
  .projection({ tradeMode: 1, fulfilledAt: 1, evaluateDeadline: 1, school: 1, campus: 1 });
db.appoint.countDocuments({ status: "COMPLETED", evaluateDeadline: { $lt: new Date() } }); // 期望 0

// 5.2 某预约的评价明细（a7 只有学生评价，服务商尚未评价；a1 双方各一条）
db.evaluate.find({ appointId: A(7) })
  .projection({ fromUserId: 1, toUserId: 1, score: 1, content: 1, serviceId: 1, merchantId: 1, reply: 1, school: 1, campus: 1 });
db.evaluate.countDocuments({ appointId: A(1) }); // 期望 2

// 5.3 信用分核对：由收到的评价重算，与 user.creditScore 比较
db.evaluate.aggregate([
  { $group: { _id: "$toUserId", delta: { $sum: { $multiply: [{ $subtract: ["$score", 3] }, 2] } } } },
  { $lookup: { from: "user", localField: "_id", foreignField: "_id", as: "u" } },
  { $unwind: "$u" },
  { $project: { nickname: "$u.nickname", stored: "$u.creditScore", computed: { $min: [150, { $max: [0, { $add: [100, "$delta"] }] }] } } }
]);
// 期望：王小明 112、李雷 102、拾光校园服务 106，三者 stored = computed

// 5.4 信用分排行（学生 Top 10，不返回手机号、学号）
db.user.find({ role: "STUDENT" }).sort({ creditScore: -1 }).limit(10)
  .projection({ nickname: 1, campus: 1, creditScore: 1 });

// 5.5 服务商评分重算（权威来源：evaluate.merchantId 非空，即“被评价方是服务商”）
db.evaluate.aggregate([
  { $match: { merchantId: { $ne: null } } },
  { $group: { _id: "$merchantId", avgScore: { $avg: "$score" }, evaluateCount: { $sum: 1 } } }
]);
// 期望：拾光校园服务 4.5 / 2
db.merchant.find({}, { name: 1, avgScore: 1, evaluateCount: 1 });

// 5.6 反例核对：服务商评价学生的记录带 serviceId 但不带 merchantId，不计入店铺评分
db.evaluate.find({ serviceId: { $ne: null } })
  .projection({ appointId: 1, fromUserId: 1, toUserId: 1, serviceId: 1, merchantId: 1, score: 1 });

// 5.7 按学校 / 校区统计评价（多校数据隔离预留字段）
db.evaluate.aggregate([
  { $group: { _id: { school: "$school", campus: "$campus" }, count: { $sum: 1 }, avgScore: { $avg: "$score" } } },
  { $sort: { "_id.campus": 1 } }
]);
```

## 6. 统计报表（管理端）

```js
// 6.1 核心指标总览
printjson({
  userCount: db.user.countDocuments(),
  studentCount: db.user.countDocuments({ role: "STUDENT" }),
  goodsTotal: db.goods.countDocuments(),
  goodsOnSale: db.goods.countDocuments({ status: "ON_SALE" }),
  appointTotal: db.appoint.countDocuments(),
  appointCompleted: db.appoint.countDocuments({ status: "COMPLETED" }),
  evaluateTotal: db.evaluate.countDocuments(),
  merchantApproved: db.merchant.countDocuments({ status: "APPROVED" }),
  serviceItemOn: db.service_item.countDocuments({ status: "ON" })
});
// 期望：userCount 8、studentCount 5、goodsTotal 22、goodsOnSale 14、appointTotal 8、appointCompleted 4、evaluateTotal 6、merchantApproved 1、serviceItemOn 4

// 6.2 四种流转模式占比：在售物品按流转模式分组
db.goods.aggregate([
  { $match: { status: "ON_SALE" } },
  { $group: { _id: "$tradeMode", count: { $sum: 1 } } },
  { $sort: { count: -1 } }
]);
// 期望：SELL 8、RENT 3、EXCHANGE 2、DONATE 1

// 6.3 流转量：已完成的预约按流转模式分组（SERVICE 为服务预约，统计“四种模式占比”时剔除）
db.appoint.aggregate([
  { $match: { status: "COMPLETED" } },
  { $group: { _id: "$tradeMode", count: { $sum: 1 } } },
  { $sort: { count: -1 } }
]);
db.appoint.aggregate([
  { $match: { status: "COMPLETED", tradeMode: { $ne: "SERVICE" } } },
  { $group: { _id: "$tradeMode", count: { $sum: 1 } } }
]);

// 6.4 分类热度（在售物品的数量、总浏览、总收藏）
db.goods.aggregate([
  { $match: { status: "ON_SALE" } },
  { $group: { _id: "$category", goodsCount: { $sum: 1 }, viewCount: { $sum: "$viewCount" }, collectCount: { $sum: "$collectCount" } } },
  { $sort: { collectCount: -1, viewCount: -1 } }
]);

// 6.5 服务商经营数据：预约量、成单量、成单率（按店铺）
db.appoint.aggregate([
  { $match: { tradeMode: "SERVICE", merchantId: { $ne: null } } },
  { $group: { _id: "$merchantId", appointTotal: { $sum: 1 }, completed: { $sum: { $cond: [{ $eq: ["$status", "COMPLETED"] }, 1, 0] } } } },
  { $addFields: { completeRate: { $round: [{ $divide: ["$completed", "$appointTotal"] }, 2] } } },
  { $lookup: { from: "merchant", localField: "_id", foreignField: "_id", as: "m" } },
  { $unwind: "$m" },
  { $project: { name: "$m.name", appointTotal: 1, completed: 1, completeRate: 1, avgScore: "$m.avgScore", evaluateCount: "$m.evaluateCount" } }
]);
// 期望：拾光校园服务 appointTotal 2、completed 2、completeRate 1、avgScore 4.5、evaluateCount 2

// 6.6 服务项目热度（按服务预约数）
db.appoint.aggregate([
  { $match: { serviceId: { $ne: null } } },
  { $group: { _id: "$serviceId", appointCount: { $sum: 1 }, completed: { $sum: { $cond: [{ $eq: ["$status", "COMPLETED"] }, 1, 0] } } } },
  { $lookup: { from: "service_item", localField: "_id", foreignField: "_id", as: "item" } },
  { $unwind: "$item" },
  { $project: { name: "$item.name", category: "$item.category", appointCount: 1, completed: 1 } },
  { $sort: { appointCount: -1 } }
]);

// 6.7 按日活跃用户数（登录成功去重，近 7 天，东八区）与按日注册量（近 30 天）
db.login_log.aggregate([
  { $match: { success: true, createdAt: { $gte: new Date(Date.now() - 7 * 86400000) } } },
  { $group: { _id: { $dateToString: { format: "%Y-%m-%d", date: "$createdAt", timezone: "+08:00" } }, users: { $addToSet: "$userId" } } },
  { $project: { activeUsers: { $size: "$users" } } },
  { $sort: { _id: 1 } }
]);
db.user.aggregate([
  { $match: { createdAt: { $gte: new Date(Date.now() - 30 * 86400000) } } },
  { $group: { _id: { $dateToString: { format: "%Y-%m-%d", date: "$createdAt", timezone: "+08:00" } }, newUsers: { $sum: 1 } } },
  { $sort: { _id: 1 } }
]);

// 6.8 按日成单量（以履约完成时间 fulfilledAt 为准）
db.appoint.aggregate([
  { $match: { status: "COMPLETED", fulfilledAt: { $ne: null } } },
  { $group: { _id: { $dateToString: { format: "%Y-%m-%d", date: "$fulfilledAt", timezone: "+08:00" } }, completed: { $sum: 1 } } },
  { $sort: { _id: 1 } }
]);

// 6.9 多校 / 校区数据分布（物品按 学校 + 校区 + 状态 分组）
db.goods.aggregate([
  { $group: { _id: { school: "$school", campus: "$campus", status: "$status" }, count: { $sum: 1 } } },
  { $sort: { "_id.school": 1, "_id.campus": 1, "_id.status": 1 } }
]);

// 6.10 冷启动推荐兜底：按 校区 + 分类 统计在售物品热度（浏览 + 收藏×3）
db.goods.aggregate([
  { $match: { status: "ON_SALE" } },
  { $group: {
    _id: { campus: "$campus", category: "$category" },
    goodsCount: { $sum: 1 },
    hot: { $sum: { $add: ["$viewCount", { $multiply: ["$collectCount", 3] }] } }
  } },
  { $sort: { hot: -1 } }
]);
```

## 7. 举报、公告与日志

```js
// 7.1 待处理举报队列（带归属人、证据快照与校区）与已驳回记录
db.report.find({ status: "PENDING" }).sort({ createdAt: 1 });
db.report.find({ status: "DISMISSED" })
  .projection({ category: 1, handleResult: 1, punishAction: 1, handlerId: 1, handledAt: 1, school: 1, campus: 1 });

// 7.2 某个对象收到的全部举报（多态索引 targetType + targetId）
db.report.find({ targetType: "GOODS", targetId: G(21) });

// 7.3 重复举报拦截：同一举报人对同一对象存在 PENDING 举报时，部分唯一索引 uk_report_pending 兜底
db.report.countDocuments({ reporterId: U3, targetType: "GOODS", targetId: G(21), status: "PENDING" }); // 期望 1
// 再次插入同条件的 PENDING 举报会被唯一索引拒绝（DuplicateKey，业务层返回 409），这里只做查询演示

// 7.4 平台公告：已发布列表（消息中心的“公告”分类）与已撤回记录
db.announcement.find({ status: "PUBLISHED" }).sort({ createdAt: -1 });
db.announcement.find({ status: "WITHDRAWN" }).projection({ title: 1, withdrawnBy: 1, withdrawnAt: 1 });

// 7.5 管理员操作日志（最新 20 条）与某服务商的处理历史
db.oper_log.find().sort({ createdAt: -1 }).limit(20);
db.oper_log.find({ targetType: "MERCHANT", targetId: M1 }).sort({ createdAt: -1 });

// 7.6 用户登录历史与失败登录排查
db.login_log.find({ userId: U1 }).sort({ createdAt: -1 }).limit(10);
db.login_log.find({ success: false }).sort({ createdAt: -1 });

// 7.7 按学校 / 校区统计举报（多校数据隔离预留字段）
db.report.aggregate([
  { $group: { _id: { school: "$school", campus: "$campus", status: "$status" }, count: { $sum: 1 } } },
  { $sort: { "_id.campus": 1, "_id.status": 1 } }
]);
```

## 8. 聊天与消息

```js
// 8.1 某会话的聊天记录（按时间正序；双方 userId 字典序拼接得到 sessionId）
const sid = [String(U1), String(U3)].sort().join("_");
db.chat_record.find({ sessionId: sid }).sort({ createdAt: 1 }).limit(20);

// 8.2 我的会话列表：按参与者索引过滤，聚合每个会话的最后一条消息与总条数（U1 有 2 个会话）
db.chat_record.aggregate([
  { $match: { participants: U1 } },
  { $sort: { createdAt: -1 } },
  { $group: { _id: "$sessionId", lastContent: { $first: "$content" }, lastMsgType: { $first: "$msgType" }, lastTime: { $first: "$createdAt" }, msgCount: { $sum: 1 } } },
  { $sort: { lastTime: -1 } }
]);

// 8.3 我的未读消息数（U1：通知未读 1，聊天未读 0）
db.chat_record.countDocuments({ receiverId: U1, read: false });
db.notice.countDocuments({ userId: U1, read: false });

// 8.4 个人站内消息（U4 的消息，按类型：撮合 / 预约 / 评价 / 系统）
db.notice.find({ userId: U4 }).sort({ createdAt: -1 })
  .projection({ type: 1, title: 1, bizType: 1, bizId: 1, read: 1, school: 1, campus: 1 });

// 8.5 消息中心分类未读数（按 type 分组）
db.notice.aggregate([
  { $match: { userId: U4, read: false } },
  { $group: { _id: "$type", unread: { $sum: 1 } } },
  { $sort: { _id: 1 } }
]);

// 8.6 通知约束核对：notice 必须指定接收人，且不存在 ANNOUNCE 广播类型（期望均为 0）
db.notice.countDocuments({ $or: [{ userId: null }, { type: "ANNOUNCE" }] });

// 8.7 按学校 / 校区统计聊天消息（消息带发送方学校/校区快照）
db.chat_record.aggregate([
  { $group: { _id: { school: "$school", campus: "$campus" }, messages: { $sum: 1 }, sessions: { $addToSet: "$sessionId" } } },
  { $project: { messages: 1, sessionCount: { $size: "$sessions" } } }
]);
```

## 9. 数据一致性巡检（答辩演示用）

```js
// 9.1 goods.collectCount 与 collect 明细是否一致（期望无输出）
db.collect.aggregate([{ $group: { _id: "$goodsId", n: { $sum: 1 } } }]).forEach((c) => {
  const n = db.goods.countDocuments({ _id: c._id, collectCount: c.n });
  if (n !== 1) print("collectCount 不一致: " + c._id);
});

// 9.2 有效预约标记一致性：
// (1) activeFlag=true 的预约必须都是 CONFIRMED（期望 0）
db.appoint.countDocuments({ activeFlag: true, status: { $ne: "CONFIRMED" } });
// (2) 同一个物品不能被两条 activeFlag=true 的预约同时锁定（期望结果为空）
db.appoint.aggregate([
  { $match: { activeFlag: true } },
  { $unwind: "$lockGoodsIds" },
  { $group: { _id: "$lockGoodsIds", activeCount: { $sum: 1 } } },
  { $match: { activeCount: { $gt: 1 } } }
]);

// 9.3 有效预约与物品状态双向巡检：
// (1) 物品是 RESERVED，但没有任何 activeFlag=true 的 CONFIRMED 预约占用它 → 待修复（期望无输出）
db.goods.find({ status: "RESERVED" }).forEach((g) => {
  const active = db.appoint.countDocuments({ lockGoodsIds: g._id, status: "CONFIRMED", activeFlag: true });
  if (active === 0) print("待修复：RESERVED 物品无有效预约 -> " + g._id + " " + g.title);
});
// (2) CONFIRMED 且 activeFlag=true 的预约，其 lockGoodsIds 对应物品应为 RESERVED（期望为空）
db.appoint.aggregate([
  { $match: { status: "CONFIRMED", activeFlag: true } },
  { $unwind: "$lockGoodsIds" },
  { $lookup: { from: "goods", localField: "lockGoodsIds", foreignField: "_id", as: "g" } },
  { $unwind: "$g" },
  { $match: { "g.status": { $ne: "RESERVED" } } },
  { $project: { appointId: "$_id", goodsId: "$g._id", goodsStatus: "$g.status" } }
]);

// 9.4 behavior 的 APPOINT / COMPLETE 是否只由需求方（fromUserId）产生，且每个物品预约恰好一条（期望无输出）
db.appoint.find({ goodsId: { $ne: null } }).forEach((a) => {
  const ap = db.behavior.countDocuments({ userId: a.fromUserId, goodsId: a.goodsId, type: "APPOINT" });
  if (ap !== 1) print("APPOINT 行为缺失或多记: " + a._id);
  if (a.status === "COMPLETED") {
    const cp = db.behavior.countDocuments({ userId: a.fromUserId, goodsId: a.goodsId, type: "COMPLETE" });
    if (cp !== 1) print("COMPLETE 行为缺失或多记: " + a._id);
  }
});

// 9.5 业务集合租户字段完整性：school / campus 快照不为空（want_buy.campus 业务上允许为空，只查 school）
// 期望无输出
[["user", "school", "campus"], ["goods", "school", "campus"], ["collect", "school", "campus"],
 ["want_buy", "school", null], ["behavior", "school", "campus"], ["appoint", "school", "campus"],
 ["evaluate", "school", "campus"], ["chat_record", "school", "campus"], ["notice", "school", "campus"],
 ["report", "school", "campus"], ["merchant", "school", "campus"], ["service_item", "school", "campus"]
].forEach(([c, sf, cf]) => {
  const conds = [{ [sf]: { $exists: false } }, { [sf]: null }];
  if (cf) conds.push({ [cf]: { $exists: false } }, { [cf]: null });
  const n = db.getCollection(c).countDocuments({ $or: conds });
  if (n > 0) print(c + " 租户字段缺失: " + n);
});

// 9.6 店铺评分与评价明细是否一致（期望无输出）
db.merchant.find().forEach((m) => {
  const r = db.evaluate.aggregate([
    { $match: { merchantId: m._id } },
    { $group: { _id: null, avgScore: { $avg: "$score" }, evaluateCount: { $sum: 1 } } }
  ]).toArray()[0] || { avgScore: 0, evaluateCount: 0 };
  if (m.evaluateCount !== r.evaluateCount || Math.abs((m.avgScore || 0) - (r.avgScore || 0)) > 1e-9) {
    print("店铺评分不一致: " + m.name);
  }
});

// 9.7 所有引用字段类型是否为 ObjectId（期望均为 0）
[["goods", "userId"], ["appoint", "fromUserId"], ["appoint", "toUserId"], ["appoint", "goodsId"],
 ["appoint", "exchangeGoodsId"], ["evaluate", "appointId"], ["collect", "goodsId"], ["behavior", "userId"],
 ["chat_record", "senderId"], ["notice", "userId"], ["report", "targetId"], ["merchant", "userId"],
 ["service_item", "merchantId"], ["oper_log", "adminId"], ["login_log", "userId"], ["sensitive_word", "createdBy"]
].forEach(([c, f]) => {
  const n = db.getCollection(c).countDocuments({ [f]: { $type: "string" } });
  if (n > 0) print(c + "." + f + " 存在非 ObjectId: " + n);
});
```
