<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-select v-model="query.status" placeholder="状态" clearable style="width:200px" @change="search">
          <el-option v-for="(v, k) in CHANGE_STATUS" :key="k" :label="v.text" :value="Number(k)" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <div class="spacer" />
        <span class="hint">客户对服务不满意可申请换人，换人后原档期释放、新阿姨置为已派单</span>
      </div>

      <el-table :data="rows" v-loading="loading">
        <el-table-column prop="orderNo" label="订单号" min-width="155" />
        <el-table-column label="客户" min-width="100">
          <template #default="{ row }">{{ row.customerName }}</template>
        </el-table-column>
        <el-table-column label="原阿姨 → 新阿姨" min-width="170">
          <template #default="{ row }">
            <span>{{ row.housekeeperName }}</span>
            <span v-if="row.newHousekeeperName" style="color:var(--brand)"> → {{ row.newHousekeeperName }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="换人原因" min-width="280" show-overflow-tooltip />
        <el-table-column label="申请时间" min-width="145">
          <template #default="{ row }">{{ fmtShort(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" min-width="100">
          <template #default="{ row }"><StatusTag :value="row.status" :map="CHANGE_STATUS" /></template>
        </el-table-column>
        <el-table-column label="操作" min-width="150" fixed="right">
          <template #default="{ row }">
            <el-button v-if="[0, 1].includes(row.status)" link type="primary" @click="handle(row)">处理</el-button>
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

    <el-dialog v-model="dlg" title="处理换人申请" width="540px">
      <el-form label-width="96px">
        <el-form-item label="订单">{{ current?.orderNo }}</el-form-item>
        <el-form-item label="换人原因">{{ current?.reason }}</el-form-item>
        <el-form-item label="处理方式">
          <el-radio-group v-model="form.pass">
            <el-radio :value="true">同意换人</el-radio>
            <el-radio :value="false">驳回申请</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.pass" label="新阿姨" required>
          <el-select v-model="form.newHousekeeperId" filterable style="width:100%" placeholder="仅列出信用分 ≥ 60 的阿姨">
            <el-option v-for="h in options" :key="h.id" :label="`${h.name} · ${h.skills} · ${h.creditScore} 分`" :value="h.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="处理意见">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="记录处理过程，写入申请单" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" @click="submit">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import StatusTag from '../components/StatusTag.vue'
import { useTable } from '../composables/useTable'
import { changeApi, housekeeperApi } from '../api'
import { CHANGE_STATUS, fmtShort } from '../utils/format'

const { rows, total, loading, query, load, search, onSizeChange, onPageChange } =
  useTable(changeApi.list, { status: '' })

const dlg = ref(false)
const current = ref(null)
const options = ref([])
const form = reactive({ pass: true, newHousekeeperId: null, remark: '' })

async function handle(row) {
  current.value = row
  form.pass = true
  form.newHousekeeperId = null
  form.remark = '已与客户确认，安排同片区阿姨接手'
  if (!options.value.length) {
    const res = await housekeeperApi.options()
    options.value = (res.data || []).filter((h) => h.id !== row.housekeeperId)
  }
  dlg.value = true
}

async function submit() {
  if (form.pass && !form.newHousekeeperId) {
    ElMessage.warning('请选择新阿姨')
    return
  }
  await changeApi.handle(current.value.id, form)
  ElMessage.success('已处理')
  dlg.value = false
  load()
}

onMounted(load)
</script>
