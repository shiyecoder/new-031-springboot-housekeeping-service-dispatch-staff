<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-select v-model="query.module" placeholder="模块" clearable style="width:200px" @change="search">
          <el-option v-for="m in modules" :key="m" :label="m" :value="m" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <el-button @click="reset">重置</el-button>
        <div class="spacer" />
        <span class="hint">后台写操作由 AOP 自动记录，异常日志保留 30 天</span>
      </div>
      <el-table :data="rows" v-loading="loading">
        <el-table-column label="时间" min-width="160">
          <template #default="{ row }">{{ fmtDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column prop="operatorName" label="操作人" min-width="110" />
        <el-table-column prop="module" label="模块" min-width="100" />
        <el-table-column prop="action" label="操作" min-width="160" />
        <el-table-column label="请求" min-width="260">
          <template #default="{ row }">
            <span class="tag plain">{{ row.requestMethod }}</span>
            <span style="margin-left:8px;font-size:12.5px">{{ row.requestUri }}</span>
          </template>
        </el-table-column>
        <el-table-column label="耗时" min-width="90">
          <template #default="{ row }">{{ row.costMs }} ms</template>
        </el-table-column>
        <el-table-column prop="ip" label="IP" min-width="120" />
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
import { useTable } from '../../composables/useTable'
import { systemApi } from '../../api'
import { fmtDateTime } from '../../utils/format'

const modules = ['档案', '派单', '订单', '打卡', '信用', '系统']
const { rows, total, loading, query, load, search, reset, onSizeChange, onPageChange } =
  useTable(systemApi.logs, { module: '' })

onMounted(load)
</script>
