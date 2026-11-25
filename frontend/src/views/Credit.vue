<template>
  <div class="page">
    <div style="display:grid;grid-template-columns:1.4fr 1fr;gap:16px">
      <div class="card">
        <div class="filters">
          <el-select v-model="query.type" placeholder="变动类型" clearable style="width:200px" @change="search">
            <el-option v-for="(v, k) in CREDIT_TYPE" :key="k" :label="v.text" :value="Number(k)" />
          </el-select>
          <el-select v-model="query.housekeeperId" placeholder="阿姨" clearable filterable style="width:220px" @change="search">
            <el-option v-for="h in options" :key="h.id" :label="`${h.name}（${h.creditScore} 分）`" :value="h.id" />
          </el-select>
          <el-button type="primary" @click="search">查询</el-button>
        </div>
        <el-table :data="rows" v-loading="loading" max-height="560">
          <el-table-column label="阿姨" min-width="100">
            <template #default="{ row }">{{ row.housekeeperName }}</template>
          </el-table-column>
          <el-table-column label="类型" min-width="110">
            <template #default="{ row }"><StatusTag :value="row.type" :map="CREDIT_TYPE" /></template>
          </el-table-column>
          <el-table-column label="变动" min-width="80">
            <template #default="{ row }">
              <b :style="{ color: row.scoreChange > 0 ? '#2E8B57' : '#C4453C' }">
                {{ row.scoreChange > 0 ? '+' : '' }}{{ row.scoreChange }}
              </b>
            </template>
          </el-table-column>
          <el-table-column prop="reason" label="原因" min-width="240" show-overflow-tooltip />
          <el-table-column label="变动后" min-width="80">
            <template #default="{ row }"><b :style="{ color: creditColor(row.scoreAfter) }">{{ row.scoreAfter }}</b></template>
          </el-table-column>
          <el-table-column label="时间" min-width="140">
            <template #default="{ row }">{{ fmtShort(row.createTime) }}</template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                         :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
                         @size-change="onSizeChange" @current-change="onPageChange" />
        </div>
      </div>

      <div class="card">
        <div class="card-head">
          <h3>待复核申诉</h3>
          <span class="sub">通过后自动恢复对应分值</span>
        </div>
        <div v-if="!appeals.length" style="padding:20px 0">
          <el-empty :image-size="70" description="没有待复核的申诉" />
        </div>
        <div v-for="a in appeals" :key="a.id" style="border:1px solid var(--line);border-radius:12px;padding:14px;margin-bottom:12px">
          <div style="display:flex;align-items:center;gap:8px">
            <b>{{ a.housekeeperName }}</b>
            <StatusTag :value="a.status" :map="APPEAL_STATUS" />
            <span class="hint" style="margin-left:auto">扣分 {{ a.scoreChange }}</span>
          </div>
          <div class="cell-sub" style="margin-top:6px">原扣分：{{ a.recordReason }}</div>
          <div style="font-size:13px;margin-top:6px">申诉理由：{{ a.reason }}</div>
          <div style="display:flex;gap:8px;margin-top:10px">
            <el-button size="small" type="primary" @click="handle(a, true)">通过并恢复分值</el-button>
            <el-button size="small" @click="handle(a, false)">驳回</el-button>
          </div>
        </div>

        <div class="card-head" style="margin-top:20px">
          <h3>信用分分布</h3>
        </div>
        <ChartBox :option="distOption" height="170px" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import StatusTag from '../components/StatusTag.vue'
import ChartBox from '../components/ChartBox.vue'
import { useTable } from '../composables/useTable'
import { creditApi, housekeeperApi } from '../api'
import { CREDIT_TYPE, APPEAL_STATUS, fmtShort, creditColor } from '../utils/format'

const { rows, total, loading, query, load, search, onSizeChange, onPageChange } =
  useTable(creditApi.list, { type: '', housekeeperId: '' })

const appeals = ref([])
const dist = ref([])
const options = ref([])

const distOption = computed(() => ({
  grid: { left: 4, right: 8, top: 16, bottom: 2, containLabel: true },
  xAxis: { type: 'category', data: dist.value.map((d) => d.label), axisLabel: { fontSize: 11, color: '#6B7378' } },
  yAxis: { type: 'value', splitLine: { lineStyle: { color: '#F1EEE7' } }, axisLabel: { fontSize: 11, color: '#6B7378' } },
  series: [{
    type: 'bar', barMaxWidth: 26, data: dist.value.map((d) => d.value),
    itemStyle: { borderRadius: [5, 5, 2, 2], color: '#0F7A6A' }
  }]
}))

async function loadAppeals() {
  const res = await creditApi.appeals({ page: 1, size: 20, status: 0 })
  appeals.value = res.data?.records || []
}

async function handle(a, pass) {
  const { value } = await import('element-plus').then((m) => m.ElMessageBox.prompt('复核意见', pass ? '通过申诉' : '驳回申诉', {
    inputValue: pass ? '情况属实，已恢复对应分值' : '证据不足，维持原扣分'
  }))
  await creditApi.handle(a.id, { pass, reply: value })
  ElMessage.success('已处理')
  loadAppeals()
  load()
}

onMounted(async () => {
  load()
  loadAppeals()
  const [d, o] = await Promise.all([creditApi.distribution(), housekeeperApi.options()])
  dist.value = d.data || []
  options.value = o.data || []
})
</script>
