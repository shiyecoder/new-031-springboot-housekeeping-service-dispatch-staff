<template>
  <div class="admin">
    <aside class="side" :class="{ collapsed }" style="background:#1B3A45">
      <div class="side-brand">
        <div class="brand-logo">阿</div>
        <div class="brand-txt" v-if="!collapsed">
          <b>阿姨接单端</b>
          <span>接单 · 打卡 · 收入</span>
        </div>
      </div>
      <nav class="menu">
        <router-link v-for="m in menus" :key="m.id" :to="m.path" :class="{ on: route.path === m.path }">
          <i><el-icon><component :is="iconOf(m.icon)" /></el-icon></i>
          <span>{{ m.name }}</span>
        </router-link>
      </nav>
      <div class="side-foot" v-if="!collapsed">信用分低于 60 分将暂停派单</div>
    </aside>

    <div class="main">
      <div class="topbar">
        <div class="fold" @click="collapsed = !collapsed">
          <el-icon><Fold v-if="!collapsed" /><Expand v-else /></el-icon>
        </div>
        <div class="crumb">阿姨工作台 / <b>{{ route.meta.title }}</b></div>
        <div class="right">
          <el-tag v-if="credit" :type="credit >= 80 ? 'success' : credit >= 60 ? 'warning' : 'danger'" effect="plain">
            信用分 {{ credit }}
          </el-tag>
          <el-dropdown @command="onCommand">
            <div class="who">
              <img class="avatar-sm" :src="avatar" alt="头像" />
              <div>
                <div class="nm">{{ user?.realName || user?.username }}</div>
                <div class="rl">阿姨</div>
              </div>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人资料</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
      <div class="content" style="background:#F6F4EF">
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
import { housekeeperApi } from '../api'

const route = useRoute()
const router = useRouter()
const collapsed = ref(false)
const credit = ref(null)
const { state, logout, loadMenus } = useUser()

const menus = computed(() => (state.menus || []).filter((m) => !(m.children && m.children.length)))
const user = computed(() => state.user)
const avatar = computed(() => state.user?.avatar || '/uploads/seed/avatar/05.jpg')

const ICONS = {
  dashboard: 'DataBoard', order: 'Tickets', calendar: 'Calendar', location: 'Location',
  credit: 'Star', review: 'ChatDotSquare', user: 'User'
}
function iconOf(name) {
  return ICONS[name] || 'Menu'
}

async function onCommand(cmd) {
  if (cmd === 'profile') {
    router.push('/hk/profile')
    return
  }
  await ElMessageBox.confirm('确认退出当前账号？', '退出登录', { type: 'warning' })
  await logout()
  router.push('/login')
}

onMounted(async () => {
  if (!state.menus.length) await loadMenus()
  try {
    const res = await housekeeperApi.mine()
    credit.value = res.data.creditScore
  } catch (e) {
    credit.value = null
  }
})
</script>
