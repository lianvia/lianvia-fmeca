import { createRouter, createWebHashHistory } from 'vue-router'
import { isLoggedIn, session } from '@/session'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    // 默认页 = 设备与 BOM 拆解（评审 v3.0：主流程起点）
    { path: '/', redirect: '/bom' },
    {
      path: '/login',
      name: 'Login',
      component: () => import('@/views/LoginView.vue'),
      meta: { title: '登录' }
    },
    {
      path: '/bom',
      name: 'DeviceBom',
      component: () => import('@/views/bom/DeviceBom.vue'),
      meta: { title: '设备与 BOM 拆解' }
    },
    {
      path: '/analysis/fmea',
      name: 'FmeaEntry',
      component: () => import('@/views/analysis/fmea/FmeaEntry.vue'),
      meta: { title: 'FMEA 分析' }
    },
    {
      path: '/analysis/fmea/list',
      name: 'FmeaList',
      component: () => import('@/views/analysis/fmea/FmeaList.vue'),
      meta: { title: 'FMEA 列表' }
    },
    // M3-07：RCM 决策（7 步向导 + 策略周期）
    {
      path: '/analysis/rcm',
      name: 'RcmDecision',
      component: () => import('@/views/analysis/rcm/RcmDecision.vue'),
      meta: { title: 'RCM 决策' }
    },
    {
      path: '/standard',
      name: 'StdWorkspace',
      component: () => import('@/views/std/StdWorkspace.vue'),
      meta: { title: '维护标准' }
    },
    {
      path: '/release',
      name: 'ReleaseWorkspace',
      component: () => import('@/views/std/ReleaseWorkspace.vue'),
      meta: { title: '发布' }
    },
    {
      path: '/data',
      name: 'DataExchange',
      component: () => import('@/views/exchange/DataExchange.vue'),
      meta: { title: '数据交换' }
    },
    {
      path: '/settings',
      name: 'SetWip',
      component: () => import('@/views/placeholder/WipPage.vue'),
      meta: { title: '设置（建设中）' }
    },
    {
      path: '/dev/wide-table',
      name: 'WideTableDemo',
      component: () => import('@/views/dev/WideTableDemo.vue'),
      meta: { title: '宽表组件验收' }
    }
  ]
})

// 未登录统一回登录页；登录后无 token 的直链也能被拦下
router.beforeEach((to) => {
  if (to.path === '/login' || to.path.startsWith('/dev/')) {
    return true
  }
  if (!isLoggedIn() || session.factoryIds.length === 0) {
    return { path: '/login', query: to.fullPath === '/' ? {} : { redirect: to.fullPath } }
  }
  return true
})

export default router
