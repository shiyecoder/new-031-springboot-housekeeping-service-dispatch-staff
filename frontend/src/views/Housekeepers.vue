<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="query.keyword" placeholder="姓名 / 手机号" clearable style="width:220px" @keyup.enter="search" />
        <el-select v-model="query.skill" placeholder="技能" clearable style="width:200px" @change="search">
          <el-option v-for="s in skills" :key="s" :label="s" :value="s" />
        </el-select>
        <el-select v-model="query.status" placeholder="状态" clearable style="width:200px" @change="search">
          <el-option label="可派单" :value="1" />
          <el-option label="服务中" :value="2" />
          <el-option label="暂停派单" :value="3" />
          <el-option label="待审核" :value="0" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <div class="spacer" />
        <el-button type="primary" plain @click="openCreate">+ 新增阿姨</el-button>
      </div>

      <el-table :data="rows" v-loading="loading" style="width:100%">
        <el-table-column label="阿姨" min-width="180">
          <template #default="{ row }">
            <div class="cell-media">
              <img :src="row.photo || '/uploads/seed/housekeeper/01.jpg'" class="avatar-sm" alt="档案照" />
              <div>
                <div class="cell-title">{{ row.name }}</div>
                <div class="cell-sub">{{ row.phone }} · {{ row.serviceArea }}</div>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="技能" min-width="180">
          <template #default="{ row }">
            <el-tag v-for="s in row.skillList" :key="s" size="small" effect="plain" style="margin-right:6px">{{ s }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="experienceYears" label="从业年限" min-width="100">
          <template #default="{ row }">{{ row.experienceYears }} 年</template>
        </el-table-column>
        <el-table-column label="信用分" min-width="110">
          <template #default="{ row }">
            <b :style="{ color: creditColor(row.creditScore) }">{{ row.creditScore }}</b>
            <span class="hint"> / 100</span>
          </template>
        </el-table-column>
        <el-table-column prop="doneOrders" label="完成单数" min-width="100" />
        <el-table-column label="状态" min-width="110">
          <template #default="{ row }">
            <StatusTag :value="row.status" :map="HK_STATUS" />
          </template>
        </el-table-column>
        <el-table-column label="操作" min-width="260" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="toSlots(row)">档期</el-button>
            <el-button v-if="row.status === 0" link type="success" @click="audit(row, true)">审核通过</el-button>
            <el-button v-if="row.status === 0" link type="danger" @click="audit(row, false)">驳回</el-button>
            <el-button v-if="row.status === 1" link type="warning" @click="toggle(row, 3)">暂停派单</el-button>
            <el-button v-if="row.status === 3" link type="success" @click="toggle(row, 1)">恢复派单</el-button>
            <el-button link @click="openAdjust(row)">调整信用分</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @size-change="onSizeChange"
          @current-change="onPageChange"
        />
      </div>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑阿姨档案' : '新增阿姨档案'" width="560px">
      <el-form :model="form" label-width="96px">
        <el-form-item label="姓名" required><el-input v-model="form.name" placeholder="阿姨真实姓名" /></el-form-item>
        <el-form-item label="手机号" required><el-input v-model="form.phone" placeholder="11 位手机号" /></el-form-item>
        <el-form-item label="技能" required>
          <el-select v-model="form.skillList" multiple placeholder="可多选" style="width:100%">
            <el-option v-for="s in skills" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
        <el-form-item label="从业年限"><el-input-number v-model="form.experienceYears" :min="0" :max="40" /></el-form-item>
        <el-form-item label="常驻片区"><el-input v-model="form.serviceArea" placeholder="如：西湖区文三路" /></el-form-item>
        <el-form-item label="健康证">
          <el-upload :show-file-list="false" :http-request="uploadCert" accept="image/*">
            <img v-if="form.healthCert" :src="form.healthCert" style="width:88px;height:88px;border-radius:8px;object-fit:cover" alt="健康证" />
            <el-button v-else>上传健康证</el-button>
          </el-upload>
          <span class="hint" style="margin-left:10px">仅支持图片，保存到项目 uploads/</span>
        </el-form-item>
        <el-form-item label="简介"><el-input v-model="form.intro" type="textarea" :rows="3" maxlength="120" show-word-limit /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="adjDlg" title="调整信用分" width="460px">
      <el-form label-width="90px">
        <el-form-item label="阿姨"><b>{{ adjRow?.name }}</b>（当前 {{ adjRow?.creditScore }} 分）</el-form-item>
        <el-form-item label="变动类型">
          <el-select v-model="adj.type" style="width:200px">
            <el-option label="好评加分 +2" :value="1" />
            <el-option label="差评扣分 -5" :value="2" />
            <el-option label="投诉扣分 -10" :value="3" />
            <el-option label="爽约扣分 -15" :value="4" />
          </el-select>
        </el-form-item>
        <el-form-item label="原因" required><el-input v-model="adj.reason" type="textarea" :rows="2" placeholder="填写事实依据，会写入信用流水" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjDlg = false">取消</el-button>
        <el-button type="primary" @click="doAdjust">确认调整</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import StatusTag from '../components/StatusTag.vue'
import { useTable } from '../composables/useTable'
import { housekeeperApi, fileApi, creditApi } from '../api'
import { HK_STATUS, creditColor } from '../utils/format'

const router = useRouter()
const skills = ['日常保洁', '育儿看护', '老人陪护', '做饭钟点']

const { rows, total, loading, query, load, search, reset, onSizeChange, onPageChange } =
  useTable(housekeeperApi.list, { keyword: '', skill: '', status: '' })

const dlg = ref(false)
const saving = ref(false)
const form = reactive({ id: null, name: '', phone: '', skillList: [], experienceYears: 3, serviceArea: '', healthCert: '', intro: '' })

function openCreate() {
  Object.assign(form, { id: null, name: '', phone: '', skillList: [], experienceYears: 3, serviceArea: '', healthCert: '', intro: '' })
  dlg.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, name: row.name, phone: row.phone, skillList: row.skillList || [],
    experienceYears: row.experienceYears, serviceArea: row.serviceArea,
    healthCert: row.healthCert, intro: row.intro
  })
  dlg.value = true
}

async function uploadCert({ file }) {
  const res = await fileApi.upload(file, 'health_cert')
  form.healthCert = res.data.url
  ElMessage.success('健康证已上传')
}

async function save() {
  if (!form.name || !/^1[3-9]\d{9}$/.test(form.phone || '')) {
    ElMessage.warning('请填写姓名与正确的手机号')
    return
  }
  if (!form.skillList.length) {
    ElMessage.warning('请至少选择一个技能')
    return
  }
  saving.value = true
  try {
    const body = { ...form, skills: form.skillList.join(',') }
    if (form.id) {
      await housekeeperApi.update(form.id, body)
    } else {
      await housekeeperApi.create(body)
    }
    ElMessage.success('已保存')
    dlg.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function audit(row, pass) {
  const { value } = await ElMessageBox.prompt(pass ? '审核意见（可空）' : '驳回原因', pass ? '审核通过' : '驳回档案', {
    inputPlaceholder: pass ? '如：资料齐全，健康证有效' : '如：健康证已过期，请重新上传',
    inputValue: pass ? '资料齐全，健康证在有效期内' : ''
  })
  await housekeeperApi.audit(row.id, { pass, remark: value })
  ElMessage.success(pass ? '已通过审核，阿姨可接单' : '已驳回并暂停派单')
  load()
}

async function toggle(row, status) {
  await ElMessageBox.confirm(
    status === 3 ? `确认暂停 ${row.name} 的派单？暂停后不会再出现在匹配结果中` : `确认恢复 ${row.name} 的派单？`,
    '变更状态', { type: 'warning' })
  await housekeeperApi.status(row.id, status)
  ElMessage.success('状态已更新')
  load()
}

const adjDlg = ref(false)
const adjRow = ref(null)
const adj = reactive({ type: 1, reason: '' })

function openAdjust(row) {
  adjRow.value = row
  adj.type = 1
  adj.reason = ''
  adjDlg.value = true
}

async function doAdjust() {
  if (!adj.reason || adj.reason.length < 5) {
    ElMessage.warning('请填写至少 5 个字的原因')
    return
  }
  const res = await creditApi.adjust({ housekeeperId: adjRow.value.id, type: adj.type, reason: adj.reason })
  ElMessage.success(`已调整：${res.data.before} → ${res.data.after} 分${res.data.suspended ? '，已自动暂停派单' : ''}`)
  adjDlg.value = false
  load()
}

function toSlots(row) {
  router.push({ path: '/slots', query: { hk: row.id } })
}

onMounted(load)
</script>
