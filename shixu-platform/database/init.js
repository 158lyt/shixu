// 拾序——数据库初始化脚本（集合校验规则 + 索引）
// 用法：
//   mongosh "mongodb://127.0.0.1:27017/shixu" init.js
//   mongosh "mongodb://用户:密码@127.0.0.1:27017/shixu?authSource=admin" init.js
// 说明：
//   1. 可重复执行。集合不存在则创建并挂校验器；已存在则用 collMod 更新校验器。
//   2. 校验级别 strict + 动作 error：写入不符合文档结构的数据会直接被拒绝。
//   3. 每次执行会先删除各集合除 _id_ 以外的旧索引再按本脚本重建，保证索引与设计一致（不影响数据）。
//   4. 不包含任何业务数据；测试数据由 seed.js 写入（先 init 再 seed）。
//   5. 允许文档存在额外字段（如 Spring Data MongoDB 自动写入的 _class），因此不设置 additionalProperties: false。

const D = db.getSiblingDB("shixu");

// ---------------------------------------------------------------- 类型简写
const str = (extra) => Object.assign({ bsonType: "string" }, extra || {});
const strN = (extra) => Object.assign({ bsonType: ["string", "null"] }, extra || {});
const oid = () => ({ bsonType: "objectId" });
const oidN = () => ({ bsonType: ["objectId", "null"] });
const num = (extra) => Object.assign({ bsonType: ["int", "long", "double"] }, extra || {});
const numN = (extra) => Object.assign({ bsonType: ["int", "long", "double", "null"] }, extra || {});
const date = () => ({ bsonType: "date" });
const dateN = () => ({ bsonType: ["date", "null"] });
const bool = (extra) => Object.assign({ bsonType: "bool" }, extra || {});
const boolN = () => ({ bsonType: ["bool", "null"] });
const arrN = (items, extra) => Object.assign({ bsonType: ["array", "null"], items }, extra || {});
const en = (values, extra) => Object.assign({ bsonType: "string", enum: values.slice() }, extra || {});
const enN = (values, extra) => Object.assign({ bsonType: ["string", "null"], enum: values.concat([null]) }, extra || {});
const obj = (properties, required, extra) =>
  Object.assign({ bsonType: "object", properties }, required ? { required } : {}, extra || {});
const objN = (properties, required, extra) =>
  Object.assign({ bsonType: ["object", "null"], properties }, required ? { required } : {}, extra || {});

// ---------------------------------------------------------------- 枚举字典（与设计文档第三节各表字段约束一致）
const CAMPUS = ["HANGKONG", "LONGQUAN"];
const CATEGORY = ["TEXTBOOK", "ELECTRONICS", "DAILY", "SPORTS", "BEAUTY", "FURNITURE"];
const CONDITION = ["BRAND_NEW", "LIKE_NEW", "SLIGHT_WEAR", "WELL_USED"];
const TRADE_MODE = ["SELL", "RENT", "EXCHANGE", "DONATE"];
const RENT_UNIT = ["DAY", "WEEK", "MONTH"];
const GOODS_STATUS = ["PENDING", "ON_SALE", "RESERVED", "COMPLETED", "OFFLINE", "REJECTED"];
const APPOINT_STATUS = ["PENDING", "CONFIRMED", "COMPLETED", "CANCELLED", "EXPIRED"];
const APPOINT_STAGE = ["HANDOVER", "IN_USE", "RETURNING"];
const CANCEL_ROLE = ["FROM", "TO", "SYSTEM", "ADMIN"];
const RESCHEDULE_STATUS = ["PENDING", "ACCEPTED", "REJECTED"];
const REAL_NAME_STATUS = ["NONE", "PENDING", "APPROVED", "REJECTED"];
const ROLE = ["STUDENT", "MERCHANT", "ADMIN"];
const USER_STATUS = ["NORMAL", "LIMITED", "BANNED"];
const WANT_BUY_STATUS = ["OPEN", "MATCHED", "CLOSED"];
const BEHAVIOR_TYPE = ["VIEW", "COLLECT", "WANT_BUY", "APPOINT", "COMPLETE"];
const NOTICE_TYPE = ["MATCH", "APPOINT", "EVALUATE", "SYSTEM"];
const NOTICE_BIZ = ["GOODS", "APPOINT", "EVALUATE", "WANT_BUY", "REPORT"];
const MERCHANT_STATUS = ["PENDING", "APPROVED", "REJECTED", "SUSPENDED"];
const SERVICE_CATEGORY = ["MOVING", "REPAIR", "CLEANING", "RECYCLE", "OTHER"];
const SERVICE_STATUS = ["ON", "OFF"];
const REPORT_TARGET = ["GOODS", "USER", "MERCHANT", "EVALUATE", "CHAT", "APPOINT"];
const REPORT_CATEGORY = ["FAKE", "PROHIBITED", "FRAUD", "ABUSE", "BREACH", "OVERCHARGE", "OTHER"];
const REPORT_STATUS = ["PENDING", "RESOLVED", "DISMISSED"];
const PUNISH_ACTION = ["NONE", "WARN", "LIMITED", "BANNED", "OFFLINE_GOODS", "SUSPEND_MERCHANT"];
const ANNOUNCEMENT_STATUS = ["PUBLISHED", "WITHDRAWN"];
const OPER_ACTION = [
  "AUDIT_REALNAME", "AUDIT_GOODS", "AUDIT_MERCHANT", "PUNISH_USER", "HANDLE_REPORT",
  "OFFLINE_GOODS", "OFFLINE_SERVICE", "SUSPEND_MERCHANT", "RESTORE_MERCHANT",
  "PUBLISH_ANNOUNCEMENT", "WITHDRAW_ANNOUNCEMENT", "REFRESH_CACHE", "BACKUP_DATA"
];
const OPER_TARGET = ["USER", "GOODS", "MERCHANT", "SERVICE_ITEM", "REPORT", "ANNOUNCEMENT", "APPOINT", "SYSTEM"];
const LOGIN_FAIL_REASON = ["LOGIN_FAILED", "BANNED"];
const WORD_CATEGORY = ["PROHIBITED_ITEM", "APPLIANCE", "INFRINGEMENT", "AD", "ABUSE", "OTHER"];

// ---------------------------------------------------------------- 校验器定义
const VALIDATORS = {};

// 1. user —— 学生 / 服务商 / 管理员统一账号
VALIDATORS.user = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      phone: str({ pattern: "^1\\d{10}$" }),
      passwordHash: str({ pattern: "^[0-9a-f]{32}$" }),
      salt: str({ minLength: 8, maxLength: 32 }),
      nickname: str({ minLength: 2, maxLength: 20 }),
      email: strN({ minLength: 1, maxLength: 100 }),
      wechatOpenId: strN({ minLength: 1, maxLength: 64 }),
      bio: strN({ maxLength: 100 }),
      avatar: strN({ maxLength: 200 }),
      school: str({ minLength: 1, maxLength: 30 }),
      campus: en(CAMPUS),
      building: strN({ maxLength: 50 }),
      college: strN({ maxLength: 50 }),
      studentNo: strN({ minLength: 1, maxLength: 20, pattern: "^\\S.*$" }),
      realName: strN({ maxLength: 20 }),
      realNameStatus: en(REAL_NAME_STATUS),
      realNameRejectReason: strN({ maxLength: 200 }),
      realNameReviewedBy: oidN(),
      realNameReviewedAt: dateN(),
      contact: strN({ maxLength: 50 }),
      privacy: obj({
        showBuilding: bool(),
        showContact: bool()
      }, ["showBuilding", "showContact"]),
      role: en(ROLE),
      creditScore: num({ minimum: 0, maximum: 150 }),
      status: en(USER_STATUS),
      statusReason: strN({ maxLength: 200 }),
      statusUpdatedBy: oidN(),
      statusUpdatedAt: dateN(),
      createdAt: date(),
      lastLoginAt: dateN(),
      updatedAt: date()
    }, [
      "_id", "phone", "passwordHash", "salt", "nickname", "school", "campus", "realNameStatus",
      "privacy", "role", "creditScore", "status", "createdAt", "updatedAt"
    ])
  )
};

// 2. goods —— 闲置物品
VALIDATORS.goods = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      userId: oid(),
      title: str({ minLength: 2, maxLength: 50 }),
      category: en(CATEGORY),
      condition: en(CONDITION),
      tradeMode: en(TRADE_MODE),
      price: num({ minimum: 0 }),
      deposit: num({ minimum: 0 }),
      rent: numN({ minimum: 0, exclusiveMinimum: true }),
      rentUnit: enN(RENT_UNIT),
      exchangeFor: strN({ maxLength: 100 }),
      campus: en(CAMPUS),
      school: str({ minLength: 1, maxLength: 30 }),
      building: strN({ maxLength: 50 }),
      pickupPlace: str({ minLength: 1, maxLength: 50 }),
      images: arrN(str({ minLength: 1, maxLength: 200 }), { maxItems: 5 }),
      tags: arrN(str({ minLength: 1, maxLength: 20 }), { maxItems: 10 }),
      description: str({ minLength: 1, maxLength: 1000 }),
      status: en(GOODS_STATUS),
      auditRemark: strN({ maxLength: 200 }),
      auditedBy: oidN(),
      auditedAt: dateN(),
      viewCount: num({ minimum: 0 }),
      collectCount: num({ minimum: 0 }),
      createdAt: date(),
      updatedAt: date()
    }, [
      "_id", "userId", "title", "category", "condition", "tradeMode", "price", "deposit", "campus", "school",
      "pickupPlace", "description", "status", "createdAt", "updatedAt"
    ])
  )
};

// 3. collect —— 收藏
VALIDATORS.collect = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      userId: oid(),
      goodsId: oid(),
      school: str({ minLength: 1, maxLength: 30 }),
      campus: en(CAMPUS),
      createdAt: date()
    }, ["_id", "userId", "goodsId", "school", "campus", "createdAt"])
  )
};

// 4. want_buy —— 求购需求
VALIDATORS.want_buy = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      userId: oid(),
      description: str({ minLength: 2, maxLength: 200 }),
      keywords: arrN(str({ minLength: 1, maxLength: 20 }), { minItems: 1, maxItems: 10 }),
      category: enN(CATEGORY),
      campus: enN(CAMPUS),
      school: str({ minLength: 1, maxLength: 30 }),
      expectPrice: numN({ minimum: 0 }),
      status: en(WANT_BUY_STATUS),
      matchedGoodsId: oidN(),
      matchedAt: dateN(),
      createdAt: date(),
      updatedAt: dateN(),
      closedAt: dateN()
    }, ["_id", "userId", "description", "keywords", "school", "status", "createdAt"])
  )
};

// 5. behavior —— 用户行为（推荐算法唯一数据源）
VALIDATORS.behavior = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      userId: oid(),
      goodsId: oidN(),
      type: en(BEHAVIOR_TYPE),
      category: enN(CATEGORY),
      refId: oidN(),
      day: strN({ pattern: "^\\d{4}-\\d{2}-\\d{2}$" }),
      school: str({ minLength: 1, maxLength: 30 }),
      campus: en(CAMPUS),
      createdAt: date()
    }, ["_id", "userId", "type", "school", "campus", "createdAt"])
  )
};

// 6. appoint —— 预约 / 履约（四种流转模式 + 服务预约）
VALIDATORS.appoint = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      fromUserId: oid(),
      toUserId: oid(),
      goodsId: oidN(),
      serviceId: oidN(),
      merchantId: oidN(),
      lockGoodsIds: {
        bsonType: "array",
        maxItems: 2,
        items: { bsonType: "objectId" }
      },
      exchangeSnapshot: objN({
        goodsId: oidN(),
        title: strN({ maxLength: 100 }),
        cover: strN({ maxLength: 200 })
      }),
      targetSnapshot: obj({
        title: str({ minLength: 1, maxLength: 100 }),
        cover: strN({ maxLength: 200 }),
        price: numN({ minimum: 0 }),
        rent: numN({ minimum: 0 }),
        rentUnit: enN(RENT_UNIT),
        deposit: numN({ minimum: 0 })
      }, ["title"]),
      tradeMode: en(["SELL", "RENT", "EXCHANGE", "DONATE", "SERVICE"]),
      appointTime: date(),
      originalAppointTime: dateN(),
      rentEndAt: dateN(),
      pickupPlace: str({ minLength: 1, maxLength: 50 }),
      remark: strN({ maxLength: 200 }),
      exchangeGoodsId: oidN(),
      exchangeItemDesc: strN({ maxLength: 100 }),
      priceDiff: numN(),
      donateTo: strN({ maxLength: 50 }),
      status: en(APPOINT_STATUS),
      stage: enN(APPOINT_STAGE),
      fromConfirmed: bool(),
      toConfirmed: bool(),
      fromConfirmedAt: dateN(),
      toConfirmedAt: dateN(),
      returnFromConfirmed: boolN(),
      returnToConfirmed: boolN(),
      returnedAt: dateN(),
      fulfilledAt: dateN(),
      evaluateDeadline: dateN(),
      deliveredAt: dateN(),
      note: strN({ maxLength: 200 }),
      reply: strN({ maxLength: 200 }),
      cancelReason: strN({ maxLength: 200 }),
      cancelledBy: oidN(),
      cancelledByRole: enN(CANCEL_ROLE),
      cancelledAt: dateN(),
      reschedule: objN({
        proposedTime: date(),
        proposedPlace: strN({ maxLength: 50 }),
        proposedBy: oid(),
        status: en(RESCHEDULE_STATUS),
        proposedAt: date(),
        respondedAt: dateN()
      }, ["proposedTime", "proposedBy", "status", "proposedAt"]),
      activeFlag: bool(),
      school: str({ minLength: 1, maxLength: 30 }),
      campus: en(CAMPUS),
      createdAt: date(),
      updatedAt: date()
    }, [
      "_id", "fromUserId", "toUserId", "targetSnapshot", "tradeMode", "appointTime", "pickupPlace",
      "status", "fromConfirmed", "toConfirmed", "activeFlag", "school", "campus", "createdAt", "updatedAt"
    ], {
      // 物品预约与服务预约二选一
      oneOf: [
        { required: ["goodsId"], properties: { goodsId: { bsonType: "objectId" } } },
        { required: ["serviceId"], properties: { serviceId: { bsonType: "objectId" } } }
      ]
    })
  )
};

// 7. evaluate —— 双向评价
VALIDATORS.evaluate = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      appointId: oid(),
      fromUserId: oid(),
      toUserId: oid(),
      goodsId: oidN(),
      serviceId: oidN(),
      merchantId: oidN(),
      score: num({ minimum: 1, maximum: 5 }),
      content: str({ minLength: 1, maxLength: 500 }),
      images: arrN(str({ minLength: 1, maxLength: 200 }), { maxItems: 3 }),
      reply: strN({ maxLength: 500 }),
      replyAt: dateN(),
      school: str({ minLength: 1, maxLength: 30 }),
      campus: en(CAMPUS),
      createdAt: date()
    }, ["_id", "appointId", "fromUserId", "toUserId", "score", "content", "school", "campus", "createdAt"])
  )
};

// 8. chat_record —— 一对一聊天记录
VALIDATORS.chat_record = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      sessionId: str({ minLength: 49, maxLength: 49 }),
      participants: {
        bsonType: "array",
        minItems: 2,
        maxItems: 2,
        items: { bsonType: "objectId" }
      },
      senderId: oid(),
      receiverId: oid(),
      content: str({ minLength: 1, maxLength: 1000 }),
      msgType: en(["TEXT", "IMAGE"]),
      read: bool(),
      school: str({ minLength: 1, maxLength: 30 }),
      campus: en(CAMPUS),
      createdAt: date()
    }, ["_id", "sessionId", "participants", "senderId", "receiverId", "content", "msgType", "read", "school", "campus", "createdAt"])
  )
};

// 9. notice —— 个人站内消息（平台公告已独立为 announcement）
VALIDATORS.notice = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      userId: oid(),
      type: en(NOTICE_TYPE),
      title: str({ minLength: 1, maxLength: 50 }),
      content: str({ minLength: 1, maxLength: 500 }),
      bizType: enN(NOTICE_BIZ),
      bizId: oidN(),
      read: bool(),
      school: str({ minLength: 1, maxLength: 30 }),
      campus: en(CAMPUS),
      createdAt: date()
    }, ["_id", "userId", "type", "title", "content", "read", "school", "campus", "createdAt"])
  )
};

// 10. merchant —— 服务商店铺
VALIDATORS.merchant = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      userId: oid(),
      name: str({ minLength: 2, maxLength: 30 }),
      contact: str({ minLength: 1, maxLength: 50 }),
      licenseImage: strN({ maxLength: 200 }),
      serviceScope: str({ minLength: 1, maxLength: 100 }),
      description: strN({ maxLength: 200 }),
      campus: en(CAMPUS),
      school: str({ minLength: 1, maxLength: 30 }),
      status: en(MERCHANT_STATUS),
      adminRemark: strN({ maxLength: 200 }),
      reviewedBy: oidN(),
      reviewedAt: dateN(),
      avgScore: num({ minimum: 0, maximum: 5 }),
      evaluateCount: num({ minimum: 0 }),
      createdAt: date(),
      updatedAt: date()
    }, ["_id", "userId", "name", "contact", "serviceScope", "campus", "school", "status", "avgScore", "evaluateCount", "createdAt"])
  )
};

// 11. service_item —— 服务项目
VALIDATORS.service_item = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      merchantId: oid(),
      category: en(SERVICE_CATEGORY),
      name: str({ minLength: 2, maxLength: 30 }),
      description: str({ minLength: 1, maxLength: 300 }),
      price: num({ minimum: 0, exclusiveMinimum: true }),
      location: str({ minLength: 1, maxLength: 50 }),
      campus: en(CAMPUS),
      school: str({ minLength: 1, maxLength: 30 }),
      status: en(SERVICE_STATUS),
      forcedOff: bool(),
      offlineReason: strN({ maxLength: 200 }),
      createdAt: date(),
      updatedAt: date()
    }, ["_id", "merchantId", "category", "name", "description", "price", "location", "campus", "school", "status", "createdAt", "updatedAt"])
  )
};

// 12. report —— 举报（多态指向 6 类对象）
VALIDATORS.report = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      reporterId: oid(),
      targetType: en(REPORT_TARGET),
      targetId: oid(),
      targetOwnerId: oidN(),
      targetSnapshot: objN({
        title: strN({ maxLength: 100 }),
        excerpt: strN({ maxLength: 200 }),
        image: strN({ maxLength: 200 })
      }),
      targetName: strN({ maxLength: 100 }),
      category: en(REPORT_CATEGORY),
      description: str({ minLength: 2, maxLength: 300 }),
      evidenceImages: arrN(str({ minLength: 1, maxLength: 200 }), { maxItems: 3 }),
      status: en(REPORT_STATUS),
      handlerId: oidN(),
      handleResult: strN({ maxLength: 200 }),
      punishAction: enN(PUNISH_ACTION),
      handledAt: dateN(),
      school: str({ minLength: 1, maxLength: 30 }),
      campus: en(CAMPUS),
      createdAt: date()
    }, ["_id", "reporterId", "targetType", "targetId", "category", "description", "status", "school", "campus", "createdAt"])
  )
};

// 13. announcement —— 平台公告
VALIDATORS.announcement = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      title: str({ minLength: 1, maxLength: 50 }),
      content: str({ minLength: 1, maxLength: 500 }),
      status: en(ANNOUNCEMENT_STATUS),
      publisherId: oid(),
      withdrawnBy: oidN(),
      withdrawnAt: dateN(),
      createdAt: date()
    }, ["_id", "title", "content", "status", "publisherId", "createdAt"])
  )
};

// 14. oper_log —— 管理员操作日志（只追加，不修改）
VALIDATORS.oper_log = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      adminId: oid(),
      action: en(OPER_ACTION),
      targetType: enN(OPER_TARGET),
      targetId: oidN(),
      detail: str({ minLength: 1, maxLength: 300 }),
      createdAt: date()
    }, ["_id", "adminId", "action", "detail", "createdAt"])
  )
};

// 15. login_log —— 登录日志（TTL 180 天）
VALIDATORS.login_log = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      userId: oidN(),
      phone: str({ pattern: "^1\\d{10}$" }),
      success: bool(),
      failReason: enN(LOGIN_FAIL_REASON),
      ip: strN({ maxLength: 45 }),
      userAgent: strN({ maxLength: 200 }),
      createdAt: date()
    }, ["_id", "phone", "success", "createdAt"])
  )
};

// 16. sensitive_word —— 敏感词库（发布内容初筛）
VALIDATORS.sensitive_word = {
  $jsonSchema: Object.assign(
    obj({
      _id: oid(),
      word: str({ minLength: 1, maxLength: 20 }),
      category: en(WORD_CATEGORY),
      enabled: bool(),
      createdBy: oidN(),
      createdAt: date()
    }, ["_id", "word", "category", "enabled", "createdAt"])
  )
};

// ---------------------------------------------------------------- 索引定义
const INDEXES = {
  user: [
    { key: { phone: 1 }, name: "uk_phone", unique: true },
    { key: { email: 1 }, name: "uk_email", unique: true, partialFilterExpression: { email: { $gt: "" } } },
    { key: { wechatOpenId: 1 }, name: "uk_wechatOpenId", unique: true, partialFilterExpression: { wechatOpenId: { $gt: "" } } },
    { key: { studentNo: 1 }, name: "uk_studentNo", unique: true, partialFilterExpression: { studentNo: { $type: "string" } } },
    { key: { role: 1 }, name: "idx_role" },
    { key: { realNameStatus: 1, createdAt: 1 }, name: "idx_realname_pending", partialFilterExpression: { realNameStatus: "PENDING" } },
    { key: { role: 1, creditScore: -1 }, name: "idx_role_credit" },
    { key: { createdAt: -1 }, name: "idx_createdAt" }
  ],
  goods: [
    { key: { status: 1, campus: 1, category: 1, createdAt: -1 }, name: "idx_status_campus_category" },
    { key: { status: 1, campus: 1, building: 1, createdAt: -1 }, name: "idx_status_campus_building" },
    { key: { status: 1, tradeMode: 1, createdAt: -1 }, name: "idx_status_tradeMode" },
    { key: { status: 1, price: 1 }, name: "idx_status_price" },
    { key: { status: 1, collectCount: -1, viewCount: -1 }, name: "idx_status_hot" },
    { key: { userId: 1, createdAt: -1 }, name: "idx_userId_createdAt" },
    { key: { status: 1, createdAt: 1 }, name: "idx_goods_pending", partialFilterExpression: { status: "PENDING" } },
    { key: { createdAt: -1 }, name: "idx_createdAt" }
  ],
  collect: [
    { key: { userId: 1, goodsId: 1 }, name: "uk_user_goods", unique: true },
    { key: { userId: 1, createdAt: -1 }, name: "idx_user_createdAt" }
  ],
  want_buy: [
    { key: { status: 1, category: 1, campus: 1 }, name: "idx_match" },
    { key: { keywords: 1, status: 1 }, name: "idx_keywords_status" },
    { key: { userId: 1, createdAt: -1 }, name: "idx_user_createdAt" }
  ],
  behavior: [
    { key: { userId: 1, goodsId: 1, day: 1 }, name: "uk_view_daily", unique: true, partialFilterExpression: { type: "VIEW" } },
    { key: { userId: 1, goodsId: 1 }, name: "idx_user_goods" },
    { key: { userId: 1, createdAt: -1 }, name: "idx_user_createdAt" },
    { key: { createdAt: -1 }, name: "idx_createdAt" }
  ],
  appoint: [
    // 仅约束"已确认的物品预约"锁定同一物品：服务预约 lockGoodsIds 为空数组，若不限定 goodsId 存在会被当作同一个 undefined 键，导致全站只能存在一条已确认服务预约
    { key: { lockGoodsIds: 1 }, name: "uk_active_lock_goods", unique: true, partialFilterExpression: { activeFlag: true, goodsId: { $type: "objectId" } } },
    { key: { goodsId: 1, fromUserId: 1 }, name: "uk_pending_user_goods", unique: true, partialFilterExpression: { status: "PENDING", goodsId: { $type: "objectId" } } },
    { key: { fromUserId: 1, status: 1, createdAt: -1 }, name: "idx_from_status_createdAt" },
    { key: { toUserId: 1, status: 1, createdAt: -1 }, name: "idx_to_status_createdAt" },
    { key: { serviceId: 1, status: 1 }, name: "idx_service_status" },
    { key: { goodsId: 1, createdAt: -1 }, name: "idx_goods_createdAt" },
    { key: { status: 1, appointTime: 1 }, name: "idx_status_appointTime" },
    { key: { status: 1, fulfilledAt: -1 }, name: "idx_status_fulfilledAt" },
    { key: { createdAt: -1 }, name: "idx_createdAt" }
  ],
  evaluate: [
    { key: { appointId: 1, fromUserId: 1 }, name: "uk_appoint_from", unique: true },
    { key: { toUserId: 1, createdAt: -1 }, name: "idx_to_createdAt" },
    { key: { goodsId: 1, createdAt: -1 }, name: "idx_goods_createdAt" },
    { key: { serviceId: 1, createdAt: -1 }, name: "idx_service_createdAt" },
    { key: { merchantId: 1, createdAt: -1 }, name: "idx_merchant_createdAt" }
  ],
  chat_record: [
    { key: { sessionId: 1, createdAt: 1 }, name: "idx_session_createdAt" },
    { key: { participants: 1, createdAt: -1 }, name: "idx_participants_createdAt" },
    { key: { receiverId: 1, read: 1 }, name: "idx_receiver_read" }
  ],
  notice: [
    { key: { userId: 1, read: 1, createdAt: -1 }, name: "idx_user_read_createdAt" },
    { key: { type: 1, createdAt: -1 }, name: "idx_type_createdAt" }
  ],
  merchant: [
    { key: { userId: 1 }, name: "uk_userId", unique: true },
    { key: { status: 1, campus: 1 }, name: "idx_status_campus" },
    { key: { status: 1, createdAt: 1 }, name: "idx_merchant_pending", partialFilterExpression: { status: "PENDING" } },
    { key: { createdAt: -1 }, name: "idx_createdAt" }
  ],
  service_item: [
    { key: { merchantId: 1, status: 1 }, name: "idx_merchant_status" },
    { key: { merchantId: 1, createdAt: -1 }, name: "idx_merchant_createdAt" },
    { key: { status: 1, campus: 1, category: 1, createdAt: -1 }, name: "idx_status_campus_category" }
  ],
  report: [
    { key: { status: 1, createdAt: 1 }, name: "idx_status_createdAt" },
    { key: { targetType: 1, targetId: 1 }, name: "idx_target" },
    { key: { reporterId: 1, createdAt: -1 }, name: "idx_reporter_createdAt" },
    { key: { reporterId: 1, targetType: 1, targetId: 1 }, name: "uk_report_pending", unique: true, partialFilterExpression: { status: "PENDING" } },
    { key: { handlerId: 1, handledAt: -1 }, name: "idx_handler_handledAt" }
  ],
  announcement: [
    { key: { status: 1, createdAt: -1 }, name: "idx_status_createdAt" },
    { key: { publisherId: 1, createdAt: -1 }, name: "idx_publisher_createdAt" }
  ],
  oper_log: [
    { key: { adminId: 1, createdAt: -1 }, name: "idx_admin_createdAt" },
    { key: { targetType: 1, targetId: 1, createdAt: -1 }, name: "idx_target_createdAt" },
    { key: { action: 1, createdAt: -1 }, name: "idx_action_createdAt" },
    { key: { createdAt: -1 }, name: "idx_createdAt" }
  ],
  login_log: [
    { key: { userId: 1, createdAt: -1 }, name: "idx_user_createdAt" },
    { key: { createdAt: 1 }, name: "idx_createdAt_ttl", expireAfterSeconds: 15552000 }
  ],
  sensitive_word: [
    { key: { word: 1 }, name: "uk_word", unique: true },
    { key: { enabled: 1, category: 1 }, name: "idx_enabled_category" }
  ]
};

// ---------------------------------------------------------------- 执行
const COLLECTIONS = Object.keys(VALIDATORS);
let created = 0, updated = 0, droppedIdx = 0, createdIdx = 0;

COLLECTIONS.forEach((name) => {
  const validator = VALIDATORS[name];
  const exists = D.getCollectionInfos({ name }).length > 0;
  if (exists) {
    D.runCommand({ collMod: name, validator, validationLevel: "strict", validationAction: "error" });
    updated++;
  } else {
    D.createCollection(name, { validator, validationLevel: "strict", validationAction: "error" });
    created++;
  }

  // 删除除 _id_ 之外的旧索引后重建，保证索引与脚本一致
  const coll = D.getCollection(name);
  coll.getIndexes().forEach((idx) => {
    if (idx.name !== "_id_") {
      coll.dropIndex(idx.name);
      droppedIdx++;
    }
  });
  (INDEXES[name] || []).forEach((spec) => {
    const opts = Object.assign({ name: spec.name }, spec.unique ? { unique: true } : {},
      spec.partialFilterExpression ? { partialFilterExpression: spec.partialFilterExpression } : {},
      spec.expireAfterSeconds !== undefined ? { expireAfterSeconds: spec.expireAfterSeconds } : {});
    coll.createIndex(spec.key, opts);
    createdIdx++;
  });
});

print("init done: collections=" + COLLECTIONS.length
  + " (created=" + created + ", updated=" + updated + ")"
  + ", indexes dropped=" + droppedIdx + ", created=" + createdIdx
  + ", validationLevel=strict, validationAction=error");
