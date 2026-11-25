<template>
  <div class="nurse-app">
    <div class="card">
      <div class="filters">
        <el-select v-model="query.status" placeholder="订单状态" clearable style="width:200px" @change="search">
          <el-option v-for="(v, k) in ORDER_STATUS" :key="k" :label="v.text" :value="Number(k)" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <div class="spacer" />
        <span class="hint">接单后请按时上户打卡，超时 30 分钟会提醒客户确认</span>
      </div>

      <el-table :data="rows" v-loading="loading">
        <el-table-column prop="orderNo" label="订单号" min-width="155" />
        <el-table-column label="服务" min-width="160">
          <template #default="{ row }">
            <div class="cell-title">{{ row.serviceType }}</div>
            <div class="cell-sub">{{ row.duration }} 小时 · {{ fmtDate(row.appointDate) }} {{ (row.appointStart || '').slice(0, 5) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="地址" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">
            <div>{{ row.address }}</div>
            <div class="cell-sub">{{ row.customerName }} {{ row.customerPhone }}</div>
          </template>
        </el-table-column>
        <el-table-column label="金额" min-width="100">
          <template #default="{ row }"><b>{{ money(row.amount) }}</b></template>
        </el-table-column>
        <el-table-column label="状态" min-width="100">
          <template #default="{ row }"><StatusTag :value="row.status" :map="ORDER_STATUS" /></template>
        </el-table-column>
        <el-table-column label="操作" min-width="150" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 1" link type="primary" @click="$router.push('/hk/checkin')">去打卡</el-button>
            <el-button v-else-if="row.status === 2" link type="success" @click="$router.push('/hk/checkin')">离户打卡</el-button>
            <el-button v-else link @click="$router.push('/hk/reviews')">查看评价</el-button>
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
import { onMounted } from 'vue'
import StatusTag from '../../components/StatusTag.vue'
import { useTable } from '../../composables/useTable'
import { orderApi } from '../../api'
import { ORDER_STATUS, money, fmtDate } from '../../utils/format'

const { rows, total, loading, query, load, search, onSizeChange, onPageChange } =
  useTable(orderApi.list, { status: '' })

onMounted(load)
</script>
