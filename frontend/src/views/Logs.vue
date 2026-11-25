<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="query.keyword" placeholder="订单号" clearable style="width:220px" @keyup.enter="search" />
        <el-select v-model="query.abnormal" placeholder="是否异常" clearable style="width:200px" @change="search">
          <el-option label="正常打卡" :value="0" />
          <el-option label="超距异常" :value="1" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <div class="spacer" />
        <span class="hint">打卡距离超过 500 米自动标记异常，需补充说明</span>
      </div>

      <el-table :data="rows" v-loading="loading">
        <el-table-column prop="orderNo" label="订单号" min-width="160" />
        <el-table-column label="阿姨" min-width="100">
          <template #default="{ row }">{{ row.housekeeperName || '—' }}</template>
        </el-table-column>
        <el-table-column label="服务" min-width="160">
          <template #default="{ row }">
            <div class="cell-title">{{ row.serviceType }}</div>
            <div class="cell-sub">{{ row.address }}</div>
          </template>
        </el-table-column>
        <el-table-column label="上户" min-width="150">
          <template #default="{ row }">{{ row.checkIn ? fmtDateTime(row.checkIn) : '—' }}</template>
        </el-table-column>
        <el-table-column label="离户" min-width="150">
          <template #default="{ row }">
            {{ row.checkOut ? fmtDateTime(row.checkOut) : '进行中' }}
            <span v-if="row.timeout" class="tag bad" style="margin-left:6px">超时未离户</span>
          </template>
        </el-table-column>
        <el-table-column label="实际工时" min-width="100">
          <template #default="{ row }">{{ row.actualHours ? row.actualHours + ' h' : '—' }}</template>
        </el-table-column>
        <el-table-column label="打卡偏差" min-width="120">
          <template #default="{ row }">
            {{ row.distanceMeters }} 米
            <span class="tag" :class="row.abnormal === 1 ? 'bad' : 'ok'" style="margin-left:6px">
              {{ row.abnormal === 1 ? '异常' : '正常' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="异常说明" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.abnormalNote || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" min-width="120" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.abnormal === 1" link type="primary" @click="note(row)">补充说明</el-button>
            <el-button link @click="$router.push(`/orders/${row.orderId}`)">订单</el-button>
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
import { ElMessage } from 'element-plus'
import { useTable } from '../composables/useTable'
import { serviceLogApi } from '../api'
import { fmtDateTime } from '../utils/format'

const { rows, total, loading, query, load, search, reset, onSizeChange, onPageChange } =
  useTable(serviceLogApi.list, { keyword: '', abnormal: '' })

async function note(row) {
  const { value } = await import('element-plus').then((m) => m.ElMessageBox.prompt('填写异常说明', '超距打卡说明', {
    inputValue: row.abnormalNote || '', inputPlaceholder: '如：小区楼栋信号问题，实际已按时到达'
  }))
  await serviceLogApi.note(row.id, value)
  ElMessage.success('已补充说明')
  load()
}

onMounted(load)
</script>
