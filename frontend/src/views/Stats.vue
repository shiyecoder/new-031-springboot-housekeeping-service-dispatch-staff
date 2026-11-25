<template>
  <div class="page">
    <div class="card">
      <div class="card-head">
        <h3>月度经营指标</h3>
        <el-date-picker v-model="month" type="month" value-format="YYYY-MM" style="margin-left:16px;width:180px" @change="loadOrder" />
      </div>
      <div class="stats">
        <div class="stat"><div class="ic"><el-icon><Tickets /></el-icon></div>
          <div><div class="v">{{ s.total || 0 }}<small>单</small></div><div class="k">订单量</div></div></div>
        <div class="stat"><div class="ic g"><el-icon><Wallet /></el-icon></div>
          <div><div class="v">{{ money(s.amount) }}</div><div class="k">成交额</div></div></div>
        <div class="stat"><div class="ic y"><el-icon><Money /></el-icon></div>
          <div><div class="v">{{ money(s.avgPrice) }}</div><div class="k">客单价</div></div></div>
        <div class="stat"><div class="ic b"><el-icon><Star /></el-icon></div>
          <div><div class="v">{{ s.avgStar || 0 }}<small>分</small></div><div class="k">平均评分</div></div></div>
      </div>
      <div style="margin-top:14px;font-size:12.5px;color:var(--text-sub)">
        完成率 {{ s.doneRate || 0 }}% · 取消率 {{ s.cancelRate || 0 }}% · 投诉率 {{ s.complaintRate || 0 }}%
      </div>
    </div>

    <div style="display:grid;grid-template-columns:1fr 1fr;gap:16px">
      <div class="card">
        <div class="card-head"><h3>订单量趋势</h3></div>
        <ChartBox :option="orderOption" height="220px" />
      </div>
      <div class="card">
        <div class="card-head"><h3>成交额趋势</h3></div>
        <ChartBox :option="amountOption" height="220px" />
      </div>
      <div class="card">
        <div class="card-head"><h3>服务类型占比</h3></div>
        <ChartBox :option="shareOption" height="220px" />
      </div>
      <div class="card">
        <div class="card-head"><h3>阿姨技能分布</h3></div>
        <ChartBox :option="skillOption" height="220px" />
      </div>
    </div>

    <div class="card">
      <div class="card-head"><h3>结算汇总</h3><span class="sub">近三个月</span></div>
      <el-table :data="settles">
        <el-table-column prop="month" label="月份" min-width="100" />
        <el-table-column prop="housekeeperName" label="阿姨" min-width="120" />
        <el-table-column prop="orderCount" label="完成单数" min-width="100" />
        <el-table-column label="服务金额" min-width="120">
          <template #default="{ row }">{{ money(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column label="应结金额" min-width="120">
          <template #default="{ row }"><b>{{ money(row.settleAmount) }}</b></template>
        </el-table-column>
        <el-table-column label="状态" min-width="100">
          <template #default="{ row }"><StatusTag :value="row.status" :map="SETTLE_STATUS" /></template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import ChartBox from '../components/ChartBox.vue'
import StatusTag from '../components/StatusTag.vue'
import { statApi, settlementApi } from '../api'
import { money, SETTLE_STATUS } from '../utils/format'

const month = ref(new Date().toISOString().slice(0, 7))
const s = reactive({})
const data = ref({})
const settles = ref([])

const bar = (rows, color = '#0F7A6A') => ({
  grid: { left: 4, right: 8, top: 20, bottom: 2, containLabel: true },
  xAxis: { type: 'category', data: rows.map((r) => r.label), axisLabel: { fontSize: 11, color: '#6B7378' } },
  yAxis: { type: 'value', splitLine: { lineStyle: { color: '#F1EEE7' } }, axisLabel: { fontSize: 11, color: '#6B7378' } },
  series: [{ type: 'bar', barMaxWidth: 24, data: rows.map((r) => r.value),
    itemStyle: { borderRadius: [5, 5, 2, 2], color } }]
})

const orderOption = computed(() => bar(data.value.monthlyOrders || []))
const amountOption = computed(() => ({
  grid: { left: 4, right: 8, top: 20, bottom: 2, containLabel: true },
  xAxis: { type: 'category', data: (data.value.monthlyAmount || []).map((r) => r.label), axisLabel: { fontSize: 11, color: '#6B7378' } },
  yAxis: { type: 'value', splitLine: { lineStyle: { color: '#F1EEE7' } }, axisLabel: { fontSize: 11, color: '#6B7378' } },
  series: [{ type: 'line', smooth: true, data: (data.value.monthlyAmount || []).map((r) => Number(r.value)),
    lineStyle: { color: '#E08C3A', width: 2 }, itemStyle: { color: '#E08C3A' },
    areaStyle: { color: 'rgba(224,140,58,.16)' } }]
}))
const shareOption = computed(() => ({
  legend: { bottom: 0, itemWidth: 8, itemHeight: 8, textStyle: { fontSize: 11, color: '#6B7378' } },
  series: [{ type: 'pie', radius: ['42%', '66%'], center: ['50%', '44%'], label: { show: false },
    data: (data.value.serviceShare || []).map((r) => ({ name: r.label, value: r.value })) }]
}))
const skillOption = computed(() => bar(data.value.skillShare || [], '#3E9E88'))

async function loadOrder() {
  const res = await statApi.order(month.value)
  Object.assign(s, res.data || {})
}

// 首次进入不传月份：后端返回「最近有成交的月份」，再回填选择器，
// 否则月初打开页面 KPI 全是 0，看不出经营情况
async function loadInitial() {
  const res = await statApi.order()
  if (res.data?.month) month.value = res.data.month
  Object.assign(s, res.data || {})
}

onMounted(async () => {
  const [d, st] = await Promise.all([statApi.dashboard(), settlementApi.list({ page: 1, size: 8 })])
  data.value = d.data || {}
  settles.value = st.data?.records || []
  loadInitial()
})
</script>
