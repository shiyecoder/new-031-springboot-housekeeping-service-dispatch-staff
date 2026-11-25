<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-date-picker v-model="query.month" type="month" value-format="YYYY-MM" placeholder="结算月份" style="width:200px" @change="search" />
        <el-select v-model="query.status" placeholder="结算状态" clearable style="width:200px" @change="search">
          <el-option v-for="(v, k) in SETTLE_STATUS" :key="k" :label="v.text" :value="Number(k)" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <div class="spacer" />
        <el-button type="primary" plain @click="generate">生成 / 重算结算单</el-button>
      </div>
      <div class="note">平台抽成 15%；阿姨处于「暂停派单」状态时结算单标记为暂停结算，需先处理投诉或申诉。</div>

      <el-table :data="rows" v-loading="loading" style="margin-top:14px">
        <el-table-column prop="month" label="月份" min-width="100" />
        <el-table-column label="阿姨" min-width="140">
          <template #default="{ row }">
            <div class="cell-title">{{ row.housekeeperName }}</div>
            <div class="cell-sub">信用分 {{ row.creditScore }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="orderCount" label="完成单数" min-width="100" />
        <el-table-column label="服务金额" min-width="120">
          <template #default="{ row }">{{ money(row.totalAmount) }}</template>
        </el-table-column>
        <el-table-column label="平台抽成" min-width="120">
          <template #default="{ row }">{{ money(row.commission) }}</template>
        </el-table-column>
        <el-table-column label="应结金额" min-width="120">
          <template #default="{ row }"><b>{{ money(row.settleAmount) }}</b></template>
        </el-table-column>
        <el-table-column label="状态" min-width="110">
          <template #default="{ row }"><StatusTag :value="row.status" :map="SETTLE_STATUS" /></template>
        </el-table-column>
        <el-table-column label="操作" min-width="120" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 0" link type="primary" @click="settle(row)">标记已结算</el-button>
            <span v-else class="hint">—</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                       :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
                       @size-change="onSizeChange" @current-change="onPageChange" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import StatusTag from '../components/StatusTag.vue'
import { useTable } from '../composables/useTable'
import { settlementApi } from '../api'
import { SETTLE_STATUS, money } from '../utils/format'

const { rows, total, loading, query, load, search, onSizeChange, onPageChange } =
  useTable(settlementApi.list, { month: '', status: '' })

async function generate() {
  const month = query.month || new Date().toISOString().slice(0, 7)
  await ElMessageBox.confirm(`按 ${month} 已完成订单生成结算单？已有记录会被重算（已结算的不变）`, '生成结算单', { type: 'warning' })
  const res = await settlementApi.generate(month)
  ElMessage.success(`已生成 ${res.data} 条结算单`)
  query.month = month
  load()
}

async function settle(row) {
  await ElMessageBox.confirm(`确认 ${row.housekeeperName} ${row.month} 的 ${money(row.settleAmount)} 已结算？`, '标记已结算', { type: 'warning' })
  await settlementApi.settle(row.id)
  ElMessage.success('已标记为已结算')
  load()
}

onMounted(load)
</script>
