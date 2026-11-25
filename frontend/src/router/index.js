import { createRouter, createWebHashHistory } from 'vue-router'
import { useUser, ROLE_HOME } from '../store/user'

/**
 * 路由按角色分区：
 *  admin / dispatcher → 后台管理（/dashboard 等）
 *  housekeeper        → 阿姨工作台（/hk/*）
 *  customer           → 客户门户（/portal/*）
 */
const routes = [
  { path: '/login', name: 'login', component: () => import('../views/Login.vue'), meta: { public: true } },
  {
    path: '/',
    component: () => import('../layout/AdminLayout.vue'),
    meta: { roles: ['admin', 'dispatcher'] },
    children: [
      { path: '', redirect: '/dashboard' },
      { path: 'dashboard', component: () => import('../views/Dashboard.vue'), meta: { title: '运营看板' } },
      { path: 'housekeepers', component: () => import('../views/Housekeepers.vue'), meta: { title: '阿姨档案' } },
      { path: 'slots', component: () => import('../views/Slots.vue'), meta: { title: '档期管理' } },
      { path: 'dispatch', component: () => import('../views/Dispatch.vue'), meta: { title: '智能派单' } },
      { path: 'orders', component: () => import('../views/Orders.vue'), meta: { title: '服务订单' } },
      { path: 'orders/:id', component: () => import('../views/OrderDetail.vue'), meta: { title: '订单详情' } },
      { path: 'logs', component: () => import('../views/Logs.vue'), meta: { title: '打卡记录' } },
      { path: 'credit', component: () => import('../views/Credit.vue'), meta: { title: '信用与申诉' } },
      { path: 'reviews', component: () => import('../views/Reviews.vue'), meta: { title: '服务评价' } },
      { path: 'complaints', component: () => import('../views/Complaints.vue'), meta: { title: '投诉工单' } },
      { path: 'changes', component: () => import('../views/Changes.vue'), meta: { title: '换人申请' } },
      { path: 'settlement', component: () => import('../views/Settlement.vue'), meta: { title: '月度结算' } },
      { path: 'stats', component: () => import('../views/Stats.vue'), meta: { title: '统计报表' } },
      { path: 'notices', component: () => import('../views/Notices.vue'), meta: { title: '公告管理' } },
      { path: 'system/users', component: () => import('../views/system/Users.vue'), meta: { title: '用户与角色' } },
      { path: 'system/logs', component: () => import('../views/system/OpLogs.vue'), meta: { title: '操作日志' } },
      { path: 'profile', component: () => import('../views/Profile.vue'), meta: { title: '个人中心' } }
    ]
  },
  {
    path: '/hk',
    component: () => import('../layout/HkLayout.vue'),
    meta: { roles: ['housekeeper'] },
    children: [
      { path: '', redirect: '/hk/workbench' },
      { path: 'workbench', component: () => import('../views/hk/Workbench.vue'), meta: { title: '我的工作台' } },
      { path: 'orders', component: () => import('../views/hk/MyOrders.vue'), meta: { title: '我的订单' } },
      { path: 'slots', component: () => import('../views/hk/MySlots.vue'), meta: { title: '我的档期' } },
      { path: 'checkin', component: () => import('../views/hk/Checkin.vue'), meta: { title: '上下户打卡' } },
      { path: 'credit', component: () => import('../views/hk/MyCredit.vue'), meta: { title: '我的信用分' } },
      { path: 'reviews', component: () => import('../views/hk/MyReviews.vue'), meta: { title: '我的评价' } },
      { path: 'profile', component: () => import('../views/Profile.vue'), meta: { title: '个人资料' } }
    ]
  },
  {
    path: '/portal',
    component: () => import('../layout/PortalLayout.vue'),
    meta: { roles: ['customer'] },
    children: [
      { path: '', redirect: '/portal/home' },
      { path: 'home', component: () => import('../views/portal/Home.vue'), meta: { title: '找服务' } },
      { path: 'create', component: () => import('../views/portal/Create.vue'), meta: { title: '预约下单' } },
      { path: 'orders', component: () => import('../views/portal/MyOrders.vue'), meta: { title: '我的订单' } },
      { path: 'complaints', component: () => import('../views/portal/MyComplaints.vue'), meta: { title: '投诉建议' } },
      { path: 'profile', component: () => import('../views/Profile.vue'), meta: { title: '个人资料' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/login' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach(async (to) => {
  const { state, bootstrap, role } = useUser()
  if (to.meta.public) {
    return true
  }
  if (!state.token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (!state.ready) {
    const ok = await bootstrap()
    if (!ok) {
      return { path: '/login' }
    }
  }
  // 角色不匹配时送回各自首页，避免空白页
  const allowed = to.matched.flatMap((r) => r.meta.roles || [])
  if (allowed.length && !allowed.includes(role.value)) {
    return ROLE_HOME[role.value] || '/login'
  }
  return true
})

export default router
