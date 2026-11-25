<template>
  <div class="login">
    <div class="art" :style="{ backgroundImage: `url(${bg})` }">
      <div class="logo" style="display:flex;align-items:center;gap:10px;font-weight:700;font-size:16px">
        <div class="brand-logo">家</div>
        家洁到家 · 家政服务平台
      </div>
      <h1>把阿姨的档期、<br />信用与每一单服务<br />都管清楚</h1>
      <p>技能匹配 · 档期避撞 · 上下户打卡 · 双向评价。信用分低于 60 分自动暂停派单，投诉 2 小时内响应。</p>
      <div class="kv">
        <div><b>{{ stat.housekeepers || 24 }}</b><span>在册阿姨</span></div>
        <div><b>{{ stat.orders || 120 }}</b><span>累计服务单</span></div>
        <div><b>{{ stat.avgStar || 4.7 }}</b><span>平均评分</span></div>
      </div>
    </div>

    <div class="form">
      <h2>登录工作台</h2>
      <div class="sub">按角色进入对应工作台，账号由管理员统一分配</div>
      <div class="roles">
        <div v-for="r in roles" :key="r.code" class="r" :class="{ on: role === r.code }" @click="pick(r)">
          {{ r.name }}
        </div>
      </div>
      <el-form :model="form" label-position="top" @keyup.enter="submit">
        <el-form-item label="账号">
          <el-input v-model="form.username" size="large" placeholder="请输入账号">
            <template #prefix><el-icon><User /></el-icon></template>
          </el-input>
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" size="large" show-password placeholder="请输入密码">
            <template #prefix><el-icon><Lock /></el-icon></template>
          </el-input>
        </el-form-item>
        <el-button type="primary" size="large" style="width:100%;margin-top:6px" :loading="loading" @click="submit">
          登 录
        </el-button>
      </el-form>
      <div class="demo">
        演示账号：admin / admin123（管理员）· dispatcher01 / 123456（派单员）<br />
        housekeeper01 / 123456（阿姨）· customer01 / 123456（客户）
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUser, ROLE_HOME } from '../store/user'
import { statApi } from '../api'
import bg from '../assets/login-bg.jpg'

const router = useRouter()
const route = useRoute()
const { login } = useUser()

const roles = [
  { code: 'customer', name: '客户', username: 'customer01' },
  { code: 'housekeeper', name: '阿姨', username: 'housekeeper01' },
  { code: 'dispatcher', name: '派单员', username: 'dispatcher01' },
  { code: 'admin', name: '管理员', username: 'admin' }
]

const role = ref('admin')
const loading = ref(false)
const form = reactive({ username: 'admin', password: 'admin123' })
const stat = reactive({})

function pick(r) {
  role.value = r.code
  form.username = r.username
  form.password = r.code === 'admin' ? 'admin123' : '123456'
}

async function submit() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入账号与密码')
    return
  }
  loading.value = true
  try {
    const user = await login(form.username, form.password)
    ElMessage.success(`欢迎回来，${user.realName || user.username}`)
    const target = route.query.redirect && ROLE_HOME[user.roleCode] === route.query.redirect
      ? route.query.redirect
      : ROLE_HOME[user.roleCode] || '/login'
    router.push(target)
  } catch (e) {
    // 错误提示已由 axios 拦截器统一处理
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  try {
    const res = await statApi.order()
    stat.orders = res.data?.total
    stat.avgStar = res.data?.avgStar
  } catch (e) {
    // 登录页拿不到统计时用默认值兜底，不影响登录
  }
})
</script>
