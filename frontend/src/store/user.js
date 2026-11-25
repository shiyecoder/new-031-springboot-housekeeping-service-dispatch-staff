import { reactive, computed } from 'vue'
import { authApi } from '../api'

/**
 * 轻量全局状态：登录态、用户信息、按角色下发的菜单。
 * token 存 localStorage，刷新后通过 /auth/profile 恢复。
 */
const state = reactive({
  token: localStorage.getItem('hk_token') || '',
  user: JSON.parse(localStorage.getItem('hk_user') || 'null'),
  menus: [],
  ready: false
})

/** 四个角色各自的首页（需求 1.3：客户 / 阿姨 / 派单员 / 管理员） */
const ROLE_HOME = {
  admin: '/dashboard',
  dispatcher: '/dashboard',
  housekeeper: '/hk/workbench',
  customer: '/portal/home'
}

const ROLE_NAME = {
  admin: '管理员',
  dispatcher: '派单员',
  housekeeper: '阿姨',
  customer: '客户'
}

export function useUser() {
  const isLogin = computed(() => !!state.token)
  const role = computed(() => state.user?.roleCode || '')
  const roleName = computed(() => ROLE_NAME[role.value] || '')

  async function login(username, password) {
    const res = await authApi.login({ username, password })
    const data = res.data
    state.token = data.token
    state.user = { ...data.userInfo, permissions: data.permissions || [] }
    localStorage.setItem('hk_token', data.token)
    localStorage.setItem('hk_user', JSON.stringify(state.user))
    await loadMenus()
    state.ready = true
    return state.user
  }

  async function loadMenus() {
    try {
      const res = await authApi.menus()
      state.menus = res.data || []
    } catch (e) {
      state.menus = []
    }
  }

  async function fetchProfile() {
    const res = await authApi.profile()
    state.user = res.data
    localStorage.setItem('hk_user', JSON.stringify(state.user))
    return state.user
  }

  async function bootstrap() {
    if (!state.token) {
      state.ready = true
      return false
    }
    try {
      await fetchProfile()
      await loadMenus()
      state.ready = true
      return true
    } catch (e) {
      state.token = ''
      state.user = null
      localStorage.removeItem('hk_token')
      localStorage.removeItem('hk_user')
      state.ready = true
      return false
    }
  }

  async function logout() {
    try {
      await authApi.logout()
    } catch (e) {
      // 退出接口失败也要清本地状态
    }
    state.token = ''
    state.user = null
    state.menus = []
    localStorage.removeItem('hk_token')
    localStorage.removeItem('hk_user')
  }

  function home() {
    return ROLE_HOME[role.value] || '/login'
  }

  function has(perm) {
    const list = state.user?.permissions || []
    return list.includes('*') || list.includes(perm)
  }

  return { state, isLogin, role, roleName, login, logout, bootstrap, fetchProfile, loadMenus, home, has, ROLE_HOME }
}

export { ROLE_HOME, ROLE_NAME }
