<template>
  <div class="page">
    <div style="display:grid;grid-template-columns:1fr 1.3fr;gap:16px">
      <div class="card">
        <div class="card-head"><h3>我的资料</h3></div>
        <div class="profile-ava">
          <img :src="form.avatar || '/uploads/seed/avatar/01.jpg'" alt="头像" />
          <el-upload :show-file-list="false" :http-request="uploadAvatar" accept="image/*">
            <el-button size="small">更换头像</el-button>
          </el-upload>
        </div>
        <el-form :model="form" label-width="80px" style="margin-top:16px">
          <el-form-item label="账号"><el-input v-model="form.username" disabled /></el-form-item>
          <el-form-item label="角色"><el-input :model-value="roleName" disabled /></el-form-item>
          <el-form-item label="姓名"><el-input v-model="form.realName" /></el-form-item>
          <el-form-item label="手机号"><el-input v-model="form.phone" /></el-form-item>
          <el-form-item>
            <el-button type="primary" @click="saveProfile">保存资料</el-button>
          </el-form-item>
        </el-form>
      </div>

      <div class="card">
        <div class="card-head"><h3>修改密码</h3><span class="sub">密码使用 BCrypt 存储，修改后需重新登录</span></div>
        <el-form :model="pwd" label-width="96px" style="max-width:420px">
          <el-form-item label="原密码" required><el-input v-model="pwd.oldPassword" type="password" show-password /></el-form-item>
          <el-form-item label="新密码" required><el-input v-model="pwd.newPassword" type="password" show-password placeholder="至少 6 位" /></el-form-item>
          <el-form-item label="确认新密码" required><el-input v-model="pwd.confirm" type="password" show-password /></el-form-item>
          <el-form-item>
            <el-button type="primary" @click="savePwd">确认修改</el-button>
          </el-form-item>
        </el-form>

        <div class="card-head" style="margin-top:20px"><h3>账号信息</h3></div>
        <dl class="dl">
          <dt>最后登录</dt><dd>{{ form.lastLoginAt ? fmtDateTime(form.lastLoginAt) : '—' }}</dd>
          <dt>创建时间</dt><dd>{{ form.createTime ? fmtDateTime(form.createTime) : '—' }}</dd>
          <dt>权限点</dt><dd>{{ (form.permissions || []).join(' · ') || '—' }}</dd>
        </dl>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { authApi, fileApi } from '../api'
import { useUser, ROLE_NAME } from '../store/user'
import { fmtDateTime } from '../utils/format'

const { state, fetchProfile, role } = useUser()
const form = reactive({ id: null, username: '', realName: '', phone: '', avatar: '', lastLoginAt: '', createTime: '', permissions: [] })
const pwd = reactive({ oldPassword: '', newPassword: '', confirm: '' })

const roleName = computed(() => ROLE_NAME[role.value] || state.user?.roleName || '')

async function load() {
  const res = await authApi.profile()
  Object.assign(form, res.data || {})
}

async function uploadAvatar({ file }) {
  const res = await fileApi.upload(file, 'avatar')
  form.avatar = res.data.url
  await authApi.updateProfile({ avatar: form.avatar, realName: form.realName, phone: form.phone })
  await fetchProfile()
  ElMessage.success('头像已更新，右上角同步显示')
}

async function saveProfile() {
  await authApi.updateProfile({ realName: form.realName, phone: form.phone, avatar: form.avatar })
  await fetchProfile()
  ElMessage.success('资料已保存')
}

async function savePwd() {
  if (!pwd.oldPassword || (pwd.newPassword || '').length < 6) {
    ElMessage.warning('请填写原密码，新密码至少 6 位')
    return
  }
  if (pwd.newPassword !== pwd.confirm) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  await authApi.password({ oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
  ElMessage.success('密码已修改')
  pwd.oldPassword = ''
  pwd.newPassword = ''
  pwd.confirm = ''
}

onMounted(load)
</script>
