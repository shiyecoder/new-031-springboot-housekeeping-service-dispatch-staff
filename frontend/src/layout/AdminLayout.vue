<template>
  <div class="admin">
    <aside class="side" :class="{ collapsed }">
      <div class="side-brand">
        <div class="brand-logo">家</div>
        <div class="brand-txt" v-if="!collapsed">
          <b>家洁到家</b>
          <span>派单与信用管理</span>
        </div>
      </div>
      <nav class="menu">
        <template v-for="m in menus" :key="m.id">
          <div class="grp" v-if="m.children && m.children.length">{{ m.name }}</div>
          <template v-if="m.children && m.children.length">
            <router-link v-for="c in m.children" :key="c.id" :to="c.path" :class="{ on: isActive(c.path) }">
              <i><el-icon><component :is="iconOf(c.icon)" /></el-icon></i>
              <span>{{ c.name }}</span>
            </router-link>
          </template>
          <router-link v-else :to="m.path" :class="{ on: isActive(m.path) }">
            <i><el-icon><component :is="iconOf(m.icon)" /></el-icon></i>
            <span>{{ m.name }}</span>
          </router-link>
        </template>
      </nav>
      <div class="side-foot" v-if="!collapsed">家洁到家 · 家政服务派单管理</div>
    </aside>

    <div class="main">
      <div class="topbar">
        <div class="fold" @click="collapsed = !collapsed">
          <el-icon><Fold v-if="!collapsed" /><Expand v-else /></el-icon>
        </div>
        <div class="crumb">家政服务 / <b>{{ route.meta.title || '运营后台' }}</b></div>
        <div class="right">
          <el-tag v-if="role === 'dispatcher'" type="warning" effect="plain" size="small">派单员视角</el-tag>
          <el-button text @click="$router.push('/profile')">
            <el-icon><User /></el-icon> 个人中心
          </el-button>
          <el-dropdown @command="onCommand">
            <div class="who">
              <img class="avatar-sm" :src="avatar" alt="头像" />
              <div>
                <div class="nm">{{ user?.realName || user?.username }}</div>
                <div class="rl">{{ roleName }}</div>
              </div>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
      <div class="content" :class="{ 'no-scroll': route.meta.title === '运营看板' }">
        <router-view />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUser } from '../store/user'

const route = useRoute()
const router = useRouter()
const collapsed = ref(false)
const { state, role, roleName, logout } = useUser()

const menus = computed(() => state.menus || [])
const user = computed(() => state.user)
const avatar = computed(() => state.user?.avatar || '/uploads/seed/avatar/01.jpg')

/** 后端只下发图标标识，这里映射成 Element Plus 图标组件 */
const ICONS = {
  dashboard: 'DataBoard', housekeeper: 'User', calendar: 'Calendar', dispatch: 'MagicStick',
  order: 'Tickets', clock: 'Clock', credit: 'Star', review: 'ChatDotSquare', complaint: 'Warning',
  money: 'Wallet', chart: 'TrendCharts', notice: 'Bell', setting: 'Setting', user: 'User',
  log: 'Document', refresh: 'Refresh', location: 'Location'
}
function iconOf(name) {
  return ICONS[name] || 'Menu'
}

function isActive(path) {
  if (!path) return false
  return route.path === path || (path !== '/dashboard' && route.path.startsWith(path))
}

async function onCommand(cmd) {
  if (cmd === 'profile') {
    router.push('/profile')
    return
  }
  await ElMessageBox.confirm('确认退出当前账号？', '退出登录', { type: 'warning' })
  await logout()
  router.push('/login')
}

onMounted(() => {
  if (!state.menus.length) {
    useUser().loadMenus()
  }
})
</script>
