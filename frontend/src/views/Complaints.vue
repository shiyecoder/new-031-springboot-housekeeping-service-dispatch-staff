<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="query.keyword" placeholder="订单号 / 问题描述" clearable style="width:240px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="状态" clearable style="width:200px" @change="search">
          <el-option v-for="(v, k) in COMPLAINT_STATUS" :key="k" :label="v.text" :value="Number(k)" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <div class="spacer" />
        <span class="hint">投诉关闭时按类型自动扣 10 分（「其他」不扣分）</span>
      </div>

      <el-table :data="rows" v-loading="loading">
        <el-table-column prop="orderNo" label="订单号" min-width="155" />
        <el-table-column label="投诉人 / 阿姨" min-width="140">
          <template #default="{ row }">
            <div class="cell-title">{{ row.customerName }}</div>
            <div class="cell-sub">被投诉：{{ row.housekeeperName }}</div>
          </template>
        </el-table-column>
        <el-table-column label="类型" min-width="110">
          <template #default="{ row }"><span class="tag warn">{{ row.type }}</span></template>
        </el-table-column>
        <el-table-column prop="content" label="问题描述" min-width="260" show-overflow-tooltip />
        <el-table-column label="提交时间" min-width="145">
          <template #default="{ row }">{{ fmtShort(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" min-width="100">
          <template #default="{ row }"><StatusTag :value="row.status" :map="COMPLAINT_STATUS" /></template>
        </el-table-column>
        <el-table-column label="处理结果" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.result || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" min-width="140" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status !== 2" link type="primary" @click="handle(row)">处理</el-button>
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

    <el-dialog v-model="dlg" title="处理投诉" width="560px">
      <el-form label-width="96px">
        <el-form-item label="订单">{{ current?.orderNo }} · {{ current?.type }}</el-form-item>
        <el-form-item label="问题描述">{{ current?.content }}</el-form-item>
        <el-form-item label="处理结果" required>
          <el-input v-model="form.result" type="textarea" :rows="3" placeholder="如：已核实，扣除信用分 10 分并向客户致歉" />
        </el-form-item>
        <el-form-item label="处理动作">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">转为处理中</el-radio>
            <el-radio :value="2">关闭投诉（按类型扣分）</el-radio>
          </el-radio-group>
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
import { complaintApi } from '../api'
import { COMPLAINT_STATUS, fmtShort } from '../utils/format'

const { rows, total, loading, query, load, search, reset, onSizeChange, onPageChange } =
  useTable(complaintApi.list, { keyword: '', status: '' })

const dlg = ref(false)
const current = ref(null)
const form = reactive({ status: 2, result: '' })

function handle(row) {
  current.value = row
  form.status = 2
  form.result = '已核实，扣除信用分 10 分并向客户致歉'
  dlg.value = true
}

async function submit() {
  if (form.status === 2 && (!form.result || form.result.length < 5)) {
    ElMessage.warning('关闭投诉需填写处理结果')
    return
  }
  await complaintApi.handle(current.value.id, form)
  ElMessage.success('已处理')
  dlg.value = false
  load()
}

onMounted(load)
</script>
