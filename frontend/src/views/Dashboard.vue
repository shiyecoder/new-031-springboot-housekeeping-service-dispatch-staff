<template>
  <div class="dash">
    <div class="stats">
      <div class="stat">
        <div class="ic"><el-icon><User /></el-icon></div>
        <div>
          <div class="v">{{ ov.onlineHousekeepers || 0 }}<small>/ {{ ov.totalHousekeepers || 0 }} 人</small></div>
          <div class="k">在架阿姨 / 在册</div>
        </div>
      </div>
      <div class="stat">
        <div class="ic y"><el-icon><Tickets /></el-icon></div>
        <div>
          <div class="v">{{ ov.monthOrders || 0 }}<small>单</small></div>
          <div class="k">本月订单（在服务 {{ ov.inService || 0 }}）</div>
        </div>
      </div>
      <div class="stat">
        <div class="ic g"><el-icon><Wallet /></el-icon></div>
        <div>
          <div class="v">{{ money(ov.monthAmount).replace('¥', '¥') }}</div>
          <div class="k">本月成交额</div>
        </div>
      </div>
      <div class="stat">
        <div class="ic b"><el-icon><Warning /></el-icon></div>
        <div>
          <div class="v">{{ ov.openComplaints || 0 }}<small>条</small></div>
          <div class="k">待处理投诉 · 待派单 {{ ov.pendingDispatch || 0 }}</div>
        </div>
      </div>
    </div>

    <div class="grid">
      <div class="cellbox">
        <div class="card-head">
          <h3>近 6 个月订单量</h3>
          <span class="sub">按创建时间统计</span>
          <span class="more" @click="$router.push('/orders')">订单明细</span>
        </div>
        <ChartBox class="chart" :option="orderOption" height="100%" />
      </div>
      <div class="cellbox">
        <div class="card-head"><h3>服务类型占比</h3></div>
        <ChartBox class="chart" :option="shareOption" height="100%" />
      </div>
      <div class="cellbox">
        <div class="card-head"><h3>成交额趋势</h3><span class="sub">已完成订单</span></div>
        <ChartBox class="chart" :option="amountOption" height="100%" />
      </div>
      <div class="cellbox">
        <div class="card-head"><h3>阿姨信用分分布</h3><span class="sub">低于 60 暂停派单</span></div>
        <ChartBox class="chart" :option="creditOption" height="100%" />
      </div>
    </div>

    <div class="bottom">
      <div class="cellbox">
        <div class="card-head"><h3>打卡异常（近 4 周）</h3></div>
        <ChartBox class="chart" :option="abnormalOption" height="100%" />
      </div>
      <div class="cellbox">
        <div class="card-head"><h3>投诉类型</h3></div>
        <ChartBox class="chart" :option="complaintOption" height="100%" />
      </div>
      <div class="cellbox">
        <div class="card-head"><h3>阿姨技能分布</h3></div>
        <ChartBox class="chart" :option="skillOption" height="100%" />
      </div>
      <div class="cellbox">
        <div class="card-head"><h3>经营指标</h3><span class="sub">{{ stat.month || '' }}</span></div>
        <div style="display:flex;flex-direction:column;gap:6px;font-size:12.5px;margin-top:4px">
          <div style="display:flex;justify-content:space-between"><span>完成率</span><b>{{ stat.doneRate || 0 }}%</b></div>
          <div style="display:flex;justify-content:space-between"><span>客单价</span><b>{{ money(stat.avgPrice) }}</b></div>
          <div style="display:flex;justify-content:space-between"><span>投诉率</span><b>{{ stat.complaintRate || 0 }}%</b></div>
          <div style="display:flex;justify-content:space-between"><span>平均评分</span><b>{{ stat.avgStar || 0 }}</b></div>
          <div style="display:flex;justify-content:space-between"><span>待审核档案</span><b>{{ ov.pendingAudit || 0 }}</b></div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import ChartBox from '../components/ChartBox.vue'
import { money } from '../utils/format'
import { statApi } from '../api'

const ov = reactive({})
const stat = reactive({})
const data = ref({})

const barOpt = (rows, color = '#0F7A6A') => ({
  grid: { left: 4, right: 8, top: 24, bottom: 2, containLabel: true },
  xAxis: { type: 'category', data: rows.map((r) => r.label), axisLine: { lineStyle: { color: '#E6E1D7' } }, axisLabel: { fontSize: 11, color: '#6B7378' } },
  yAxis: { type: 'value', splitLine: { lineStyle: { color: '#F1EEE7' } }, axisLabel: { fontSize: 11, color: '#6B7378' } },
  series: [{
    type: 'bar',
    data: rows.map((r) => r.value),
    barMaxWidth: 26,
    itemStyle: { borderRadius: [5, 5, 2, 2], color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: '#37A08D' }, { offset: 1, color }] } }
  }]
})

const orderOption = computed(() => barOpt(data.value.monthlyOrders || []))
const creditOption = computed(() => barOpt(data.value.creditDistribution || [], '#E08C3A'))
const abnormalOption = computed(() => barOpt(data.value.abnormalTrend || [], '#C4453C'))
const skillOption = computed(() => barOpt((data.value.skillShare || []).slice(0, 5), '#4A6E8A'))

const shareOption = computed(() => {
  const rows = data.value.serviceShare || []
  return {
    grid: { left: 4, right: 16, top: 10, bottom: 2, containLabel: true },
    xAxis: { type: 'value', show: false },
    yAxis: { type: 'category', data: rows.map((r) => r.label), axisLine: { show: false }, axisTick: { show: false }, axisLabel: { fontSize: 11.5, color: '#6B7378' } },
    series: [{
      type: 'bar',
      data: rows.map((r) => r.percent),
      barMaxWidth: 14,
      label: { show: true, position: 'right', formatter: '{c}%', fontSize: 11, color: '#6B7378' },
      itemStyle: { borderRadius: 6, color: '#0F7A6A' }
    }]
  }
})

const amountOption = computed(() => {
  const rows = data.value.monthlyAmount || []
  return {
    grid: { left: 4, right: 12, top: 24, bottom: 2, containLabel: true },
    xAxis: { type: 'category', data: rows.map((r) => r.label), axisLine: { lineStyle: { color: '#E6E1D7' } }, axisLabel: { fontSize: 11, color: '#6B7378' } },
    yAxis: { type: 'value', splitLine: { lineStyle: { color: '#F1EEE7' } }, axisLabel: { fontSize: 11, color: '#6B7378' } },
    series: [{
      type: 'line',
      smooth: true,
      data: rows.map((r) => Number(r.value)),
      lineStyle: { width: 2, color: '#E08C3A' },
      itemStyle: { color: '#E08C3A' },
      areaStyle: { color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: 'rgba(224,140,58,.24)' }, { offset: 1, color: 'rgba(224,140,58,0)' }] } }
    }]
  }
})

const complaintOption = computed(() => {
  const rows = data.value.complaintShare || []
  return {
    tooltip: { trigger: 'item' },
    legend: { bottom: 0, itemWidth: 8, itemHeight: 8, textStyle: { fontSize: 11, color: '#6B7378' } },
    series: [{
      type: 'pie',
      radius: ['46%', '68%'],
      center: ['50%', '44%'],
      label: { show: false },
      data: rows.map((r) => ({ name: r.label, value: r.value }))
    }]
  }
})

async function load() {
  const [a, b, c] = await Promise.all([statApi.overview(), statApi.dashboard(), statApi.order()])
  Object.assign(ov, a.data || {})
  data.value = b.data || {}
  Object.assign(stat, c.data || {})
}

onMounted(load)
</script>
