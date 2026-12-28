// 统一接口出口：页面只从 '@/api' 引入，不再直接引用 mock.js。
// 每个函数内部按 USE_MOCK 开关走 mock.js 假数据或走真实后端接口。
export * from './user'
export * from './goods'
export * from './appoint'
export * from './evaluate'
export * from './chat'
export * from './notice'
export * from './wantBuy'
export * from './service'
export * from './report'
export * from './admin'
export { USE_MOCK } from './mock'
