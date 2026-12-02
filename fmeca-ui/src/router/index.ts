import { createRouter, createWebHashHistory } from 'vue-router'
import { isLoggedIn, session } from '@/session'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: '/analysis/fmea' },
    {
      path: '/login',
      name: 'Login',
      component: () => import('@/views/LoginView.vue'),
      meta: { title: '登录' }
    },
    {
      path: '/analysis/fmea',
      name: 'FmeaEntry',
      component: () => import('@/views/analysis/fmea/FmeaEntry.vue'),
      meta: { title: '功能与 FMEA 录入' }
    },
    {
      path: '/analysis/fmea/list',
      name: 'FmeaList',
      component: () => import('@/views/analysis/fmea/FmeaList.vue'),
      meta: { title: 'FMEA 列表' }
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
