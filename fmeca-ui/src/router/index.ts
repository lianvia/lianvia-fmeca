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
    // M3/M4 里程碑占位：RCM 决策 / 维护标准 / 发布 / 设置
    {
      path: '/analysis/rcm',
      name: 'RcmWip',
      component: () => import('@/views/placeholder/WipPage.vue'),
      meta: { title: 'RCM 决策（建设中）' }
    },
    {
      path: '/standard',
      name: 'StdWip',
      component: () => import('@/views/placeholder/WipPage.vue'),
      meta: { title: '维护标准（建设中）' }
    },
    {
      path: '/release',
      name: 'PubWip',
      component: () => import('@/views/placeholder/WipPage.vue'),
      meta: { title: '发布（建设中）' }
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
