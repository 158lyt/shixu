# 拾序前端

面向高校闲置物品的流转与智慧匹配平台 —— 前端（课程设计）

## 运行

```bash
npm install
npm run dev      # http://localhost:5173，/api 代理到 http://127.0.0.1:8080
npm run build
npm run preview
```

需要 Node.js 18+。若 PowerShell 提示 `npm.ps1` 无法运行，请改用 `npm.cmd run dev` / `npm.cmd run build`。

## 技术栈

Vue 3.5 + Vite 5 + Vue Router 4 + Pinia 2 + Axios 1，无第三方 UI 库。路径别名 `@` → `src`。

## 目录结构

```
src/api/index.js           统一出口：页面只从 '@/api' 引入
src/api/request.js         Axios 实例、Bearer token 注入、响应体解包、401 处理
src/api/user.js            用户与认证接口
src/api/goods.js           物品 / 收藏 / 推荐 / 行为接口
src/api/wantBuy.js         求购接口
src/api/appoint.js         预约与履约接口
src/api/evaluate.js        评价接口
src/api/chat.js            会话与消息接口
src/api/notice.js          站内消息与公告接口
src/api/report.js          举报接口
src/api/service.js         服务商资料 / 服务项目 / 经营数据 / 服务端预约评价接口
src/api/admin.js           管理端接口（审核、举报、统计导出、日志、系统维护）
src/api/mock.js            假数据与假接口实现，顶层唯一开关 USE_MOCK
src/stores/user.js         登录态（token、userInfo、role、merchantStatus）
src/utils/constants.js     与数据库设计 / 接口清单对齐的枚举与映射
src/utils/ui.js            轻量 toast 提示
src/styles/global.css      全局主题与公共样式（黄色系）
src/views/                 30 个页面（学生端 / 服务商端 / 管理端 / 登录注册 / 404）
public/images/             本地占位图（goods-*.svg、qual-*.svg 等）
```

## 页面与路由

学生端：`/goods` 闲置广场、`/goods/:id` 物品详情、`/publish` 发布闲置、`/my-goods` 我的发布、`/orders` 我的预约、`/appoint/:id` 预约详情、`/want-buy` 求购广场、`/collect` 收藏、`/messages` 消息中心、`/chat/:id` 会话、`/evaluate/:id` 评价、`/my-reports` 我的举报、`/profile` 个人主页、`/verify` 实名认证、`/services` 校园服务。

服务商端：`/merchant/apply` 入驻申请、`/merchant/services` 服务管理、`/merchant/appoints` 预约处理、`/merchant/reviews` 评价回复、`/merchant/stats` 经营数据（`/merchant` 重定向到服务管理）。

管理端：`/admin` 后台首页、`/admin/users` 用户管理、`/admin/merchants` 服务商管理、`/admin/content` 内容审核、`/admin/reports` 举报处理、`/admin/stats` 数据统计、`/admin/system` 系统维护。

登录 `/login`、注册 `/register`；未匹配路由进入 404。默认首页为 `/goods`。

## 接口约定

- 前缀默认 `/api`（可用 `VITE_API_BASE` 覆盖），开发环境代理到 `http://127.0.0.1:8080`。
- 返回体 `{ code, message, data }`：`0` 成功 / `401` 未登录 / `403` 无权限 / `404` 不存在 / `500` 异常。
- 鉴权头 `Authorization: Bearer <token>`；登录后 token 存 `localStorage.token`。
- 分页参数 `page` 从 0 开始，返回 `content` + `totalElements`；api 模块统一取 `content`。
- 环境变量 `VITE_USE_MOCK=true` 走 mock.js；不设置或为 false 走真实后端（`npm run build` 默认走真实接口）。

## 字段与枚举（与接口清单 v1.3 / 差异清单对齐）

- 角色 `STUDENT / MERCHANT / ADMIN`；账号状态 `NORMAL / LIMITED / BANNED`；实名 `NONE / PENDING / APPROVED / REJECTED`。
- 物品状态 `PENDING / ON_SALE / RESERVED / COMPLETED / OFFLINE / REJECTED`；流转 `SELL / RENT / EXCHANGE / DONATE`；成色 `BRAND_NEW / LIKE_NEW / SLIGHT_WEAR / WELL_USED`。
- 校区 `HANGKONG / LONGQUAN`（航空港校区 / 龙泉校区），学校固定为成都信息工程大学，楼栋为 1~21 号楼。
- 预约 `PENDING / CONFIRMED / COMPLETED / CANCELLED / EXPIRED`，租赁阶段 `HANDOVER / IN_USE / RETURNING`。
- 服务商 `NONE / PENDING / APPROVED / SUSPENDED / REJECTED`；服务项目 `ON / OFF`；求购 `OPEN / MATCHED / CLOSED`；举报 `PENDING / RESOLVED / DISMISSED`；公告 `PUBLISHED / WITHDRAWN`。
- 完整枚举与中文映射集中在 `src/utils/constants.js`。

## 演示数据与角色

- 假登录账号：`13800000001 / 123456`（也可用 `zhang@campus.edu.cn` 登录），在 `src/api/mock.js` 顶部维护。
- 演示数据含 34 件闲置物品（g1–g34，覆盖售卖、出租、置换、赠送）、服务项目、求购、预约 / 服务预约 / 评价 / 举报 / 通知 / 日志等；角色与入驻状态由 `mockProfile` / `mockMyMerchant` 决定，不再提供演示身份切换入口。
- 未登录/学生/服务商可浏览 `/goods`、`/goods/:id`、`/want-buy`、`/services`；管理员只读浏览广场，管理端顶栏与下拉菜单有「回到广场」入口；服务商账号仅能使用服务商后台，不能访问发布闲置 / 求购 / 评价等学生写页面。
- 发布、预约、评价、聊天等写操作以接口鉴权为准，前端路由守卫只做体验层兜底。

## 联调说明

- `src/api/mock.js` 是纯假数据层，不连数据库。`src/api/*.js` 中每个函数按 `USE_MOCK` 切换 mock 与真实请求，页面只从 `@/api` 引入。
- 新增 / 调整接口时：在对应 `src/api/*.js` 增加函数（mock 分支调用 mock.js），并在 `mock.js` 提供同名假实现。
- 真实接口路径见各模块顶部注释，字段命名以《拾序-接口清单 v1.3》与《拾序-前端业务差异修改清单》为准。

## 已知说明

- 图片目前为本地 SVG 占位与本地预览（mock 下上传返回占位 / DataURL），联调时接后端 `POST /upload`。
- 管理员按文档独立于学生端，其职责为管理后台；管理端顶栏/下拉菜单提供「回到广场」入口，管理员在广场仅可浏览（隐藏发布、预约、收藏、联系卖家、举报等操作）。
- 构建验证：`npm run build` 通过（Vite 5，约 166 个模块）。
