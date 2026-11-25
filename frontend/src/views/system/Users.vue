<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="query.keyword" placeholder="账号 / 姓名 / 手机号" clearable style="width:240px" @keyup.enter="search" />
        <el-select v-model="query.roleCode" placeholder="角色" clearable style="width:200px" @change="search">
          <el-option label="管理员" value="admin" />
          <el-option label="派单员" value="dispatcher" />
          <el-option label="阿姨" value="housekeeper" />
          <el-option label="客户" value="customer" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <div class="spacer" />
        <el-button type="primary" plain @click="openCreate">+ 新增账号</el-button>
      </div>
      <el-table :data="rows" v-loading="loading">
        <el-table-column label="账号" min-width="190">
          <template #default="{ row }">
            <div class="cell-media">
              <img :src="row.avatar || '/uploads/seed/avatar/01.jpg'" class="avatar-sm" alt="头像" />
              <div>
                <div class="cell-title">{{ row.username }}</div>
                <div class="cell-sub">{{ row.realName }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="角色" min-width="110">
          <template #default="{ row }"><span class="tag brand">{{ roleName(row.roleCode) }}</span></template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" min-width="130" />
        <el-table-column label="状态" min-width="90">
          <template #default="{ row }">
            <span class="tag" :class="row.status === 1 ? 'ok' : 'bad'">{{ row.status === 1 ? '正常' : '禁用' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="最后登录" min-width="150">
          <template #default="{ row }">{{ row.lastLoginAt ? fmtShort(row.lastLoginAt) : '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" min-width="200" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link @click="resetPwd(row)">重置密码</el-button>
            <el-button link :type="row.status === 1 ? 'danger' : 'success'" @click="toggle(row)">
              {{ row.status === 1 ? '禁用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                       :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
                       @size-change="onSizeChange" @current-change="onPageChange" />
      </div>
    </div>

    <div class="card">
      <div class="card-head"><h3>角色与权限</h3><span class="sub">分配菜单后，对应角色重新登录即可看到新菜单</span></div>
      <el-table :data="roles">
        <el-table-column prop="name" label="角色" min-width="110" />
        <el-table-column prop="code" label="编码" min-width="120" />
        <el-table-column prop="remark" label="职责" min-width="280" show-overflow-tooltip />
        <el-table-column prop="memberCount" label="成员数" min-width="90" />
        <el-table-column label="菜单数" min-width="90">
          <template #default="{ row }">{{ (row.menuIds || []).length }}</template>
        </el-table-column>
        <el-table-column label="操作" min-width="140" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.code !== 'admin'" link type="primary" @click="openAssign(row)">分配菜单</el-button>
            <span v-else class="hint">全部权限</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑账号' : '新增账号'" width="500px">
      <el-form label-width="90px">
        <el-form-item label="登录账号" required><el-input v-model="form.username" :disabled="!!form.id" /></el-form-item>
        <el-form-item label="姓名"><el-input v-model="form.realName" /></el-form-item>
        <el-form-item label="手机号"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="角色" required>
          <el-select v-model="form.roleCode" style="width:200px">
            <el-option label="管理员" value="admin" />
            <el-option label="派单员" value="dispatcher" />
            <el-option label="阿姨" value="housekeeper" />
            <el-option label="客户" value="customer" />
          </el-select>
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" placeholder="留空则新建默认 123456 / 编辑不改密码" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="assignDlg" title="为角色分配菜单" width="560px">
      <div class="hint" style="margin-bottom:10px">
        已隐藏「菜单管理」选项（系统内置，不可分配给业务角色）
      </div>
      <el-checkbox-group v-model="checked">
        <div v-for="m in menus" :key="m.id" style="width:48%;display:inline-block;margin:4px 0">
          <el-checkbox :value="m.id">{{ m.name }}</el-checkbox>
        </div>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="assignDlg = false">取消</el-button>
        <el-button type="primary" @click="saveMenus">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useTable } from '../../composables/useTable'
import { systemApi } from '../../api'
import { fmtShort } from '../../utils/format'

const { rows, total, loading, query, load, search, onSizeChange, onPageChange } =
  useTable(systemApi.users, { keyword: '', roleCode: '' })

const roles = ref([])
const menus = ref([])
const checked = ref([])
const dlg = ref(false)
const assignDlg = ref(false)
const currentRole = ref(null)
const form = reactive({ id: null, username: '', realName: '', phone: '', roleCode: 'dispatcher', password: '' })

function roleName(code) {
  return { admin: '管理员', dispatcher: '派单员', housekeeper: '阿姨', customer: '客户' }[code] || code
}

function openCreate() {
  Object.assign(form, { id: null, username: '', realName: '', phone: '', roleCode: 'dispatcher', password: '' })
  dlg.value = true
}

function openEdit(row) {
  Object.assign(form, { id: row.id, username: row.username, realName: row.realName, phone: row.phone, roleCode: row.roleCode, password: '' })
  dlg.value = true
}

async function save() {
  if (!form.username) {
    ElMessage.warning('请填写登录账号')
    return
  }
  await systemApi.saveUser(form)
  ElMessage.success('已保存')
  dlg.value = false
  load()
  loadRoles()
}

async function resetPwd(row) {
  const { value } = await ElMessageBox.prompt(`为 ${row.username} 设置新密码`, '重置密码', { inputValue: '123456' })
  await systemApi.resetPwd(row.id, value)
  ElMessage.success('密码已重置')
}

async function toggle(row) {
  await ElMessageBox.confirm(`确认${row.status === 1 ? '禁用' : '启用'}账号 ${row.username}？`, '变更状态', { type: 'warning' })
  await systemApi.toggleUser(row.id, row.status === 1 ? 0 : 1)
  ElMessage.success('已更新')
  load()
}

function openAssign(row) {
  currentRole.value = row
  checked.value = [...(row.menuIds || [])]
  assignDlg.value = true
}

async function saveMenus() {
  await systemApi.assignMenus(currentRole.value.id, checked.value)
  ElMessage.success('菜单已更新，对应角色重新登录后生效')
  assignDlg.value = false
  loadRoles()
}

async function loadRoles() {
  const res = await systemApi.roles()
  roles.value = res.data || []
}

onMounted(async () => {
  load()
  loadRoles()
  const res = await systemApi.menus(1)
  menus.value = res.data || []
})
</script>
