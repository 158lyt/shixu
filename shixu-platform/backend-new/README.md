# 拾序后端（shixu-platform / backend-new）

面向高校闲置物品的流转与智慧匹配平台 —— 后端。按《拾序-接口清单v1.md》《拾序-数据库设计.md》《课程设计要求》实现。

> 目录说明：本工程暂名 `backend-new`（原 `shixu-platform/backend` 草稿已移到桌面 `backend-草稿`）。等旧的空目录 `backend` 解锁删除后，可把本目录改名为 `backend`。

## 技术栈

- JDK 21、Maven 3.10、Spring Boot 3.5.16、Spring Cloud 2025.0.3
- Eureka（注册发现）+ Gateway（统一入口 8080 + 跨域）+ OpenFeign（服务间调用）+ Spring Cloud LoadBalancer
- Spring Data MongoDB（库 `shixu`，沿用 `database/init.js` 的校验器与索引，`auto-index-creation: false`）
- Spring Data Redis（登录会话 + 列表/推荐缓存）
- 老的 Ribbon / Hystrix 在新版 Spring Cloud 已移除：负载均衡用 Spring Cloud LoadBalancer，熔断降级用 **Resilience4j**（`spring-cloud-starter-circuitbreaker-resilience4j` + OpenFeign `circuitbreaker.enabled: true` + 每个 Feign 客户端的 `fallbackFactory`）
- 熔断配置（有 Feign 调用的 5 个服务 `application.yml` 的 `resilience4j` 段）：滑动窗口 10 次、最少 5 次调用、失败率 ≥50% 熔断、熔断 15 秒后进入半开；超时 6 秒；下游 4xx 业务响应不计入失败
- 降级策略：用户服务不可用 → 卖家昵称/信用分降级为 null，列表与详情照常返回；物品服务不可用 → 预约/审核等关键操作返回 503「物品服务暂时不可用，请稍后再试」，推荐降级为 `{strategy: HOT, items: []}`；通知、行为上报、店均分回写失败只记日志；空推荐结果不写缓存。降级时日志打印「xxx服务调用失败，进入熔断降级: CircuitBreaker '...' is OPEN ...」，答辩演示可停掉某个服务触发

## 模块与端口

| 模块 | 端口 | 职责 |
|---|---|---|
| shixu-common | – | 统一返回体 `{code,message,data}`、全局异常、登录态拦截器（`@PublicApi`）、时间格式、密码工具、跨服务 DTO |
| shixu-eureka | 8761 | 注册中心 |
| shixu-gateway | 8080 | 前端唯一入口：`/api/**` 按前缀 `StripPrefix=1` 转发到各服务 |
| shixu-user-service | 8081 | 注册、登录、退出、我的资料、实名认证、图片上传/访问（`/api/files/**`）、内部用户接口 |
| shixu-goods-service | 8082 | 物品列表/详情/发布/编辑/上下架/我的发布/同类、收藏、求购与撮合、敏感词初筛、管理端物品审核内部接口 |
| shixu-social-service | 8083 | 预约与履约状态机、过期定时任务、评价、聊天、站内消息、举报、公告读取、内部通知/预约接口 |
| shixu-merchant-service | 8084 | 入驻申请、服务项目、经营统计、管理端服务商/服务项目内部接口 |
| shixu-recommend-service | 8085 | 行为采集（VIEW 按天去重）、基于物品的协同过滤、分类/热门降级、推荐缓存 |
| shixu-admin-service | 8086 | `/admin/**` 26 个接口：用户/实名、服务商、内容审核、举报处理、公告、日志、统计与 CSV 导出、缓存刷新、备份、敏感词 |

网关路由：`/api/user/**`、`/api/upload`、`/api/files/**` → user；`/api/goods/**` → goods；`/api/want-buy/**` → goods；`/api/appoint/**`、`/api/evaluate/**`、`/api/chat/**`、`/api/notice/**`、`/api/report/**` → social；`/api/merchant/**`、`/api/service/**` → merchant；`/api/recommend/**` → recommend；`/api/admin/**` → admin。`/internal/**` 只供服务间 Feign 调用，网关不暴露。

## 启动

依赖：MongoDB（已 `init.js` 初始化校验器与索引）、Redis。

```bash
# 0. 数据库（只需要时执行；seed 会清空 16 个集合并写入固定测试数据）
mongosh "mongodb://root:182110@127.0.0.1:27017/shixu?authSource=admin" database/init.js
mongosh "mongodb://root:182110@127.0.0.1:27017/shixu?authSource=admin" database/seed.js

# 1. 构建（在 backend-new 目录）
mvn -DskipTests package

# 2. 依次启动（每个窗口一个；也可以在 IDEA 里分别运行各 Application 类）
java -jar shixu-eureka/target/shixu-eureka-1.0.0.jar
java -jar shixu-gateway/target/shixu-gateway-1.0.0.jar
java -jar shixu-user-service/target/shixu-user-service-1.0.0.jar
java -jar shixu-goods-service/target/shixu-goods-service-1.0.0.jar
java -jar shixu-social-service/target/shixu-social-service-1.0.0.jar
java -jar shixu-merchant-service/target/shixu-merchant-service-1.0.0.jar
java -jar shixu-recommend-service/target/shixu-recommend-service-1.0.0.jar
java -jar shixu-admin-service/target/shixu-admin-service-1.0.0.jar
```

配置（各服务 `application.yml`，均可用环境变量覆盖）：`MONGO_URI`（默认 `mongodb://root:182110@127.0.0.1:27017/shixu?authSource=admin`）、`REDIS_HOST`、`REDIS_PORT`、`UPLOAD_DIR`（默认 `./upload`）、`BACKUP_DIR`（默认 `./backup`）。

seed 测试账号（密码均为 `123456`）：管理员 `13900000001`；已实名学生 `13800000001`（王小明）/`13800000003`（李雷）/`13800000004`（韩梅梅）；未实名学生 `13800000002`；实名待审核 `13800000005`；已入驻服务商 `13900000002`；服务商待审核 `13900000003`。

## 约定与实现说明

- 登录态：登录/注册返回 `token`，Redis 存 `shixu:token:{token} -> userId`（72 小时），请求头 `Authorization: Bearer <token>`。各服务共用的 `AuthInterceptor` 解析 token 后从 `user` 集合读取角色/实名/账号状态（管理员审核、封禁、改角色即时生效）；标 `@PublicApi` 的接口公开，带了有效 token 仍会识别当前用户。
- 权限：学生端写操作（发布/编辑/上下架物品、预约、求购、评价）要求「非管理员（STUDENT 或 MERCHANT）+ 已实名 + 非 LIMITED」——服务商账号同时拥有学生端全部功能（另外通过服务商端接口管理店铺，店铺 APPROVED 才能管理服务项目）；管理员只能浏览闲置广场（公开接口）与使用 `/admin/**`，调用收藏/聊天/举报等学生端功能一律 403；`/admin/**` 要求 `ADMIN`；`/internal/**` 由网关屏蔽。
- 时间：统一东八区；输出 `yyyy-MM-dd HH:mm:ss`，输入宽松解析（`yyyy-MM-dd HH:mm[:ss]`、ISO `T` 格式等）。
- 图片上传：返回 `{ url: "/api/files/yyyy/MM/32位uuid.png" }`，经网关读取本地 `upload/` 目录，前端 `/api` 代理可直接访问。
- 预约过期：social-service 定时任务每分钟处理（`PENDING` 过约定时间 → `EXPIRED`；`CONFIRMED` 过约定时间 24 小时未履约且非租赁使用中 → `EXPIRED` 并释放物品，`cancelledByRole = SYSTEM`）。
- 管理端统计：`range = day`（今天）/ `week`（近 7 天）/ `month`（近 30 天）；`trend` 固定近 7 天（`date` 为 `M-d`）。服务商经营统计 `range = day / week（近 7 天）/ month（近 30 天）/ all`。
- 备份：不新增数据库集合，备份文件与 `meta.json` 存在本地 `backup/<backupId>/`，`GET /api/admin/backup` 扫描目录返回；每天 03:00 自动备份一次（`type = 自动`）。

### 与文档的对应（接口清单 v1.4 / 数据库设计 / init.js 已同步）

1. `appoint` 集合补充字段 `reply`、`note`、`deliveredAt` 与 `reschedule.proposedPlace`，`report` 集合补充 `targetName`：已写入《拾序-数据库设计.md》对应表，`init.js` 校验器已加约束并重新执行生效。
2. 求购兼容旧字段：`POST/PUT /want-buy` 未传 `keywords` 时用 `title`（按空格/逗号拆分）作为关键词；`expectPrice = 0` 视为不限。
3. 求购关键词匹配：包含匹配；关键词 ≥3 字时允许连续两字命中（与前端原型一致）；物品审核通过上架时反向匹配 OPEN 求购。
4. 预约时间、改期时间必须晚于当前时间（改期时间还需早于租赁归还时间）。
5. `email` 登录失败且查不到手机号时，`login_log.phone` 写占位 `10000000000`（校验器要求 `^1\d{10}$`）。
6. 敏感词管理（P2）按 REST 风格实现：`GET/POST /api/admin/sensitive-word`、`PUT/DELETE /api/admin/sensitive-word/{id}`。
7. 权限：服务商账号（`MERCHANT`）同时拥有学生端全部功能；管理员只能公开浏览闲置广场 + `/admin/**`，学生端写接口与收藏、聊天、举报、入驻申请一律 403。
8. 登录日志 / 操作日志 / 举报 / 用户等管理端数据：admin-service 直接读共享库相应集合；会改变其他服务数据的动作（物品审核/下架、服务商审核、服务项目下架、店均分回写、通知落库、推荐缓存）通过 Feign 调对应服务的内部接口完成。
