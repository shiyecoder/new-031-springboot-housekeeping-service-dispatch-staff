<template>
  <div class="portal">
    <div class="pnav">
      <div class="logo">
        <div class="brand-logo">家</div>
        <span>家洁到家</span>
      </div>
      <nav>
        <router-link v-for="m in menus" :key="m.id" :to="m.path" :class="{ on: route.path === m.path }">
          {{ m.name }}
        </router-link>
      </nav>
      <div class="right">
        <el-button text @click="$router.push('/portal/orders')">
          <el-icon><Tickets /></el-icon> 我的订单
        </el-button>
        <el-dropdown @command="onCommand">
          <div class="who" style="display:flex;align-items:center;gap:8px;cursor:pointer">
            <img class="avatar-sm" :src="avatar" alt="头像" />
            <span style="font-size:13px">{{ user?.realName || user?.username }}</span>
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

    <router-view />

    <div class="pfoot">
      <div class="wrap">
        <div style="max-width:320px">
          <b>家洁到家 · 家政服务派单平台</b>
          阿姨档案与信用分公开可查，服务过程打卡留痕，投诉 2 小时内响应。
        </div>
        <div>
          <b>服务类型</b>
          日常保洁 · 育儿看护 · 老人陪护 · 做饭钟点
        </div>
        <div>
          <b>服务保障</b>
          打卡定位校验 · 双向评价 · 不满意可换人 · 按月结算
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUser } from '../store/user'

const route = useRoute()
const router = useRouter()
const { state, logout, loadMenus } = useUser()

const menus = computed(() => (state.menus || []).filter((m) => !(m.children && m.children.length)))
const user = computed(() => state.user)
const avatar = computed(() => state.user?.avatar || '/uploads/seed/avatar/04.jpg')

async function onCommand(cmd) {
  if (cmd === 'profile') {
    router.push('/portal/profile')
    return
  }
  await ElMessageBox.confirm('确认退出当前账号？', '退出登录', { type: 'warning' })
  await logout()
  router.push('/login')
}

onMounted(() => {
  if (!state.menus.length) loadMenus()
})
</script>
