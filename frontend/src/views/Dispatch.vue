<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-select v-model="q.serviceType" placeholder="服务类型" style="width:200px">
          <el-option v-for="s in types" :key="s" :label="s" :value="s" />
        </el-select>
        <el-date-picker v-model="q.date" type="date" value-format="YYYY-MM-DD" placeholder="服务日期" style="width:200px" />
        <el-input v-model="q.address" placeholder="服务地址（用于计算距离）" style="width:300px" />
        <el-input-number v-model="q.duration" :min="2" :max="12" controls-position="right" style="width:130px" />
        <el-button type="primary" :loading="loading" @click="match">匹配阿姨</el-button>
      </div>
      <div class="note">
        排序权重：技能匹配 40% · 档期可用 30% · 距离 20% · 信用分 10%。信用分低于 60 分、或存在未处理投诉的阿姨不会出现在结果中。
      </div>
    </div>

    <div class="card" v-if="results.length">
      <div class="card-head">
        <h3>匹配结果</h3>
        <span class="sub">共 {{ results.length }} 位候选，按匹配度倒序</span>
      </div>
      <div style="display:flex;flex-direction:column;gap:12px">
        <div v-for="r in results" :key="r.housekeeperId"
             style="display:flex;align-items:center;gap:14px;border:1px solid var(--line);border-radius:12px;padding:14px">
          <img :src="r.photo || '/uploads/seed/housekeeper/01.jpg'" class="avatar-sm" style="width:52px;height:52px" alt="阿姨照片" />
          <div style="flex:1">
            <div style="display:flex;align-items:center;gap:10px">
              <b style="font-size:15px">{{ r.name }}</b>
              <span class="tag brand">匹配度 {{ r.matchScore }}%</span>
              <span class="tag" :class="r.available ? 'ok' : 'bad'">{{ r.available ? '可派单' : (r.onService ? '服务中' : '无空闲档期') }}</span>
            </div>
            <div class="cell-sub" style="margin-top:4px">
              技能 {{ r.skills }} · 从业 {{ r.experienceYears }} 年 · 距地址 {{ r.distanceKm }} km · 信用分
              <b :style="{ color: creditColor(r.creditScore) }">{{ r.creditScore }}</b>
            </div>
            <div class="cell-sub">档期：{{ r.slotText }} · 技能匹配 {{ r.skillFit }}%</div>
          </div>
          <el-button @click="viewDetail(r)">查看档案</el-button>
          <el-button type="primary" :disabled="!r.available" @click="assign(r)">指派</el-button>
        </div>
      </div>
    </div>

    <div class="card" v-else>
      <el-empty description="填写服务类型与地址后点击「匹配阿姨」，系统会按技能、档期、距离与信用分给出候选" />
    </div>

    <el-dialog v-model="assignDlg" title="确认指派" width="520px">
      <el-form label-width="96px">
        <el-form-item label="订单">
          <el-select v-model="assignForm.orderId" filterable placeholder="选择待派单的订单" style="width:100%">
            <el-option v-for="o in pendingOrders" :key="o.id"
                       :label="`${o.orderNo} · ${o.serviceType} · ${o.appointDate}`" :value="o.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="阿姨"><b>{{ current?.name }}</b>（匹配度 {{ current?.matchScore }}%）</el-form-item>
        <el-form-item label="派单说明">
          <el-input v-model="assignForm.remark" type="textarea" :rows="2" placeholder="如：客户指定，技能匹配度高" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignDlg = false">取消</el-button>
        <el-button type="primary" @click="doAssign">确认指派</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="detailDlg" title="阿姨档案" width="520px">
      <el-descriptions :column="2" border v-if="current">
        <el-descriptions-item label="姓名">{{ current.name }}</el-descriptions-item>
        <el-descriptions-item label="信用分">{{ current.creditScore }}</el-descriptions-item>
        <el-descriptions-item label="技能">{{ current.skills }}</el-descriptions-item>
        <el-descriptions-item label="从业年限">{{ current.experienceYears }} 年</el-descriptions-item>
        <el-descriptions-item label="常驻片区">{{ current.serviceArea }}</el-descriptions-item>
        <el-descriptions-item label="距离">{{ current.distanceKm }} km</el-descriptions-item>
        <el-descriptions-item label="联系电话">{{ current.phone }}</el-descriptions-item>
        <el-descriptions-item label="档期">{{ current.slotText }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { dispatchApi, orderApi } from '../api'
import { creditColor } from '../utils/format'

const types = ['日常保洁', '育儿看护', '老人陪护', '做饭钟点']
const q = reactive({
  serviceType: '日常保洁',
  date: new Date(Date.now() + 86400000 * 2).toISOString().slice(0, 10),
  address: '杭州市西湖区文三路 88 号',
  duration: 4
})
const results = ref([])
const loading = ref(false)
const assignDlg = ref(false)
const detailDlg = ref(false)
const current = ref(null)
const pendingOrders = ref([])
const assignForm = reactive({ orderId: null, remark: '按技能与档期智能推荐' })

async function match() {
  if (!q.serviceType) {
    ElMessage.warning('请选择服务类型')
    return
  }
  loading.value = true
  try {
    const res = await dispatchApi.match(q)
    results.value = res.data || []
    if (!results.value.length) {
      ElMessage.info('没有符合条件的阿姨，请换个日期或服务类型')
    }
  } finally {
    loading.value = false
  }
}

async function assign(r) {
  current.value = r
  assignForm.remark = `匹配度 ${r.matchScore}%，档期 ${r.slotText}`
  if (!pendingOrders.value.length) {
    const res = await orderApi.list({ page: 1, size: 50, status: 0 })
    pendingOrders.value = res.data?.records || []
  }
  if (!pendingOrders.value.length) {
    ElMessage.warning('当前没有待派单的订单')
    return
  }
  assignForm.orderId = pendingOrders.value[0].id
  assignDlg.value = true
}

async function doAssign() {
  if (!assignForm.orderId) {
    ElMessage.warning('请选择订单')
    return
  }
  await orderApi.assign(assignForm.orderId, {
    housekeeperId: current.value.housekeeperId,
    dispatchType: 1,
    remark: assignForm.remark
  })
  ElMessage.success(`已指派 ${current.value.name}`)
  assignDlg.value = false
  pendingOrders.value = []
}

function viewDetail(r) {
  current.value = r
  detailDlg.value = true
}

onMounted(match)
</script>
