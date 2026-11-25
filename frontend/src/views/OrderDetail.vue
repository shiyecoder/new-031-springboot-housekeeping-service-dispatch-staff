<template>
  <div class="page" v-loading="loading">
    <div class="page-head">
      <h2>{{ o.orderNo }}</h2>
      <p>
        <StatusTag :value="o.status" :map="ORDER_STATUS" />
        <span style="margin-left:10px">{{ o.serviceType }} · {{ o.duration }} 小时 · {{ money(o.amount) }}</span>
      </p>
      <div class="ops">
        <el-button @click="$router.back()">返回</el-button>
        <el-button v-if="o.status === 2" type="success" @click="complete">强制完成</el-button>
        <el-button v-if="[0, 1].includes(o.status)" type="danger" plain @click="cancel">取消订单</el-button>
      </div>
    </div>

    <div style="display:grid;grid-template-columns:1.45fr 1fr;gap:16px">
      <div class="card">
        <div class="card-head"><h3>订单信息</h3></div>
        <dl class="dl">
          <dt>客户</dt><dd>{{ o.customerName }} · {{ o.customerPhone }}</dd>
          <dt>服务类型</dt><dd>{{ o.serviceType }}（{{ o.duration }} 小时）</dd>
          <dt>预约时间</dt><dd>{{ fmtDate(o.appointDate) }} {{ (o.appointStart || '').slice(0, 5) }}</dd>
          <dt>服务地址</dt><dd>{{ o.address }}</dd>
          <dt>金额</dt><dd><b>{{ money(o.amount) }}</b></dd>
          <dt>派单阿姨</dt><dd>
            <template v-if="o.housekeeperName">{{ o.housekeeperName }} · 信用分
              <b :style="{ color: creditColor(o.creditScore) }">{{ o.creditScore }}</b>
            </template>
            <span v-else class="hint">尚未派单</span>
          </dd>
          <dt>派单方式</dt><dd>{{ o.dispatchType === 1 ? '智能推荐' : o.dispatchType === 2 ? '人工指派' : '—' }} {{ o.dispatchRemark ? '· ' + o.dispatchRemark : '' }}</dd>
          <dt>客户备注</dt><dd>{{ o.remark || '—' }}</dd>
          <dt>下单时间</dt><dd>{{ fmtDateTime(o.createTime) }}</dd>
          <dt v-if="o.cancelReason">取消原因</dt><dd v-if="o.cancelReason">{{ o.cancelReason }}</dd>
        </dl>
      </div>

      <div class="card">
        <div class="card-head"><h3>履约与打卡</h3></div>
        <template v-if="o.serviceLog">
          <dl class="dl">
            <dt>上户打卡</dt><dd>{{ fmtDateTime(o.serviceLog.checkIn) }}</dd>
            <dt>离户打卡</dt><dd>{{ o.serviceLog.checkOut ? fmtDateTime(o.serviceLog.checkOut) : '未打卡' }}</dd>
            <dt>打卡偏差</dt><dd>
              {{ o.serviceLog.distanceMeters }} 米
              <span class="tag" :class="o.serviceLog.abnormal === 1 ? 'bad' : 'ok'" style="margin-left:6px">
                {{ o.serviceLog.abnormal === 1 ? '超距异常' : '正常' }}
              </span>
            </dd>
            <dt>实际工时</dt><dd>{{ o.serviceLog.actualHours ? o.serviceLog.actualHours + ' 小时' : '进行中' }}</dd>
            <dt>异常说明</dt><dd>{{ o.serviceLog.abnormalNote || '—' }}</dd>
          </dl>
          <div class="thumbs" style="margin-top:14px" v-if="o.serviceLog.beforePhoto || o.serviceLog.afterPhoto">
            <img v-if="o.serviceLog.beforePhoto" :src="o.serviceLog.beforePhoto" alt="服务前" />
            <img v-if="o.serviceLog.afterPhoto" :src="o.serviceLog.afterPhoto" alt="服务后" />
          </div>
        </template>
        <el-empty v-else :image-size="60" description="阿姨尚未上户打卡" />
        <template v-if="!o.serviceLog">
          <dl class="dl" style="margin-top:6px">
            <dt>预约上门</dt><dd>{{ fmtDate(o.appointDate) }} {{ (o.appointStart || '').slice(0, 5) }}</dd>
            <dt>服务时长</dt><dd>{{ o.duration }} 小时</dd>
            <dt>预计完成</dt><dd>{{ expectEnd }}</dd>
          </dl>
          <div class="hint" style="margin-top:12px;line-height:1.9">
            · 阿姨上户与离户各打卡一次，实际工时以打卡时间计算<br />
            · 打卡定位与上方服务地址偏差超过 500 米会标记异常，需填写说明<br />
            · 阿姨忘记打卡时，由派单员在订单列表「强制完成」兜底
          </div>
        </template>
      </div>
    </div>

    <div class="card">
      <div class="card-head"><h3>订单时间线</h3><span class="sub">派单 → 打卡 → 评价 → 投诉 / 换人</span></div>
      <el-timeline>
        <el-timeline-item v-for="(t, i) in o.timeline || []" :key="i" :timestamp="fmtDateTime(t.time)" placement="top">
          <b>{{ t.node }}</b>
          <div class="cell-sub">{{ t.desc }}</div>
        </el-timeline-item>
      </el-timeline>
      <el-empty v-if="!(o.timeline || []).length" :image-size="70" description="暂无过程记录" />
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import StatusTag from '../components/StatusTag.vue'
import { orderApi } from '../api'
import { ORDER_STATUS, money, fmtDate, fmtDateTime, creditColor } from '../utils/format'

const route = useRoute()
const o = ref({})
const loading = ref(false)

// 预计完成时间 = 预约开始 + 服务时长，仅用于没打卡时给派单员一个参照
const expectEnd = computed(() => {
  const start = (o.value.appointStart || '').slice(0, 5)
  if (!start) return '—'
  const [h, m] = start.split(':').map(Number)
  const total = h * 60 + m + Number(o.value.duration || 0) * 60
  const hh = String(Math.floor((total % 1440) / 60)).padStart(2, '0')
  const mm = String(total % 60).padStart(2, '0')
  return `${hh}:${mm}`
})

async function load() {
  loading.value = true
  try {
    const res = await orderApi.detail(route.params.id)
    o.value = res.data || {}
  } finally {
    loading.value = false
  }
}

async function complete() {
  await ElMessageBox.confirm('确认强制完成该订单？系统会按上户时间计算实际工时并释放阿姨状态', '强制完成', { type: 'warning' })
  await orderApi.complete(o.value.id)
  ElMessage.success('已完成')
  load()
}

async function cancel() {
  const { value } = await ElMessageBox.prompt('取消原因', '取消订单', { inputPlaceholder: '如：客户临时出差取消', type: 'warning' })
  await orderApi.cancel(o.value.id, value)
  ElMessage.success('已取消')
  load()
}

onMounted(load)
</script>
