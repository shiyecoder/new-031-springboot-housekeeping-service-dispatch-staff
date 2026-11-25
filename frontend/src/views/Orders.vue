<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="query.keyword" placeholder="订单号 / 地址" clearable style="width:220px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="状态" clearable style="width:200px" @change="search">
          <el-option v-for="(v, k) in ORDER_STATUS" :key="k" :label="v.text" :value="Number(k)" />
        </el-select>
        <el-select v-model="query.serviceType" placeholder="服务类型" clearable style="width:200px" @change="search">
          <el-option v-for="s in types" :key="s" :label="s" :value="s" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
      </div>

      <el-table :data="rows" v-loading="loading">
        <el-table-column prop="orderNo" label="订单号" min-width="160" />
        <el-table-column label="客户" min-width="110">
          <template #default="{ row }">
            <div class="cell-title">{{ row.customerName }}</div>
            <div class="cell-sub">{{ row.customerPhone }}</div>
          </template>
        </el-table-column>
        <el-table-column label="服务" min-width="150">
          <template #default="{ row }">
            <div class="cell-title">{{ row.serviceType }}</div>
            <div class="cell-sub">{{ row.duration }} 小时 · {{ fmtDate(row.appointDate) }} {{ (row.appointStart || '').slice(0, 5) }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="address" label="地址" min-width="220" show-overflow-tooltip />
        <el-table-column label="金额" min-width="110">
          <template #default="{ row }"><b class="num">{{ money(row.amount) }}</b></template>
        </el-table-column>
        <el-table-column label="阿姨" min-width="120">
          <template #default="{ row }">
            <span v-if="row.housekeeperName">{{ row.housekeeperName }}</span>
            <span v-else class="hint">未派单</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" min-width="100">
          <template #default="{ row }"><StatusTag :value="row.status" :map="ORDER_STATUS" /></template>
        </el-table-column>
        <el-table-column label="下单时间" min-width="150">
          <template #default="{ row }">{{ fmtShort(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" min-width="170" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="$router.push(`/orders/${row.id}`)">详情</el-button>
            <el-button v-if="row.status === 0" link type="primary" @click="openAssign(row)">派单</el-button>
            <el-button v-if="row.status === 2" link type="success" @click="complete(row)">强制完成</el-button>
            <el-button v-if="[0, 1].includes(row.status)" link type="danger" @click="cancel(row)">取消</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                       :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
                       @size-change="onSizeChange" @current-change="onPageChange" />
      </div>
    </div>

    <el-dialog v-model="dlg" title="派单" width="520px">
      <el-form label-width="96px">
        <el-form-item label="订单"><b>{{ current?.orderNo }}</b> · {{ current?.serviceType }} {{ current?.duration }} 小时</el-form-item>
        <el-form-item label="选择阿姨" required>
          <el-select v-model="assign.housekeeperId" filterable style="width:100%" placeholder="仅列出可派单（信用 ≥ 60）的阿姨">
            <el-option v-for="h in options" :key="h.id" :label="`${h.name} · ${h.skills} · 信用 ${h.creditScore}`" :value="h.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="派单说明">
          <el-input v-model="assign.remark" type="textarea" :rows="2" placeholder="如：客户指定阿姨，人工指派" />
        </el-form-item>
        <el-form-item label="提示">
          <span class="hint">派单会占用该阿姨当天的空闲档期；无可用档期会被拒绝</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" @click="doAssign">确认派单</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import StatusTag from '../components/StatusTag.vue'
import { useTable } from '../composables/useTable'
import { orderApi, housekeeperApi } from '../api'
import { ORDER_STATUS, money, fmtDate, fmtShort } from '../utils/format'

const types = ['日常保洁', '育儿看护', '老人陪护', '做饭钟点']
const { rows, total, loading, query, load, search, reset, onSizeChange, onPageChange } =
  useTable(orderApi.list, { keyword: '', status: '', serviceType: '' })

const dlg = ref(false)
const current = ref(null)
const options = ref([])
const assign = reactive({ housekeeperId: null, remark: '' })

async function openAssign(row) {
  current.value = row
  assign.housekeeperId = null
  assign.remark = '人工指派'
  if (!options.value.length) {
    const res = await housekeeperApi.options()
    options.value = res.data || []
  }
  dlg.value = true
}

async function doAssign() {
  if (!assign.housekeeperId) {
    ElMessage.warning('请选择阿姨')
    return
  }
  await orderApi.assign(current.value.id, { ...assign, dispatchType: 2 })
  ElMessage.success('已派单')
  dlg.value = false
  load()
}

async function complete(row) {
  await ElMessageBox.confirm(`确认把 ${row.orderNo} 标记为已完成？将按上户时间计算实际工时`, '强制完成', { type: 'warning' })
  await orderApi.complete(row.id)
  ElMessage.success('已完成')
  load()
}

async function cancel(row) {
  const { value } = await ElMessageBox.prompt('取消原因', `取消订单 ${row.orderNo}`, {
    inputPlaceholder: '如：客户临时出差取消', type: 'warning'
  })
  await orderApi.cancel(row.id, value)
  ElMessage.success('已取消')
  load()
}

onMounted(load)
</script>
