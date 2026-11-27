import { createRouter, createWebHashHistory } from 'vue-router'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: '/dev/wide-table' },
    {
      path: '/dev/wide-table',
      name: 'WideTableDemo',
      component: () => import('@/views/dev/WideTableDemo.vue'),
      meta: { title: '宽表组件验收' }
    }
  ]
})

export default router
