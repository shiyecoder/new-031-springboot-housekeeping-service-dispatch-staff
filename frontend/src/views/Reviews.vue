<template>
  <div class="page">
    <div style="display:grid;grid-template-columns:1fr 2fr;gap:16px">
      <div class="card">
        <div class="card-head"><h3>评分概览</h3></div>
        <div style="text-align:center;padding:6px 0 14px">
          <div style="font-size:40px;font-weight:700;color:#E08C3A">{{ dist.avg || 0 }}</div>
          <div class="hint">共 {{ dist.total || 0 }} 条评价</div>
        </div>
        <div style="display:flex;flex-direction:column;gap:8px">
          <div v-for="r in dist.rows || []" :key="r.label" style="display:flex;align-items:center;gap:10px;font-size:12.5px">
            <span style="width:36px">{{ r.label }}</span>
            <el-progress :percentage="pct(r.value)" :show-text="false" :stroke-width="8" color="#E08C3A" style="flex:1" />
            <span style="width:34px;text-align:right;color:var(--text-muted)">{{ r.value }}</span>
          </div>
        </div>
      </div>

      <div class="card">
        <div class="filters">
          <el-select v-model="query.star" placeholder="评分" clearable style="width:200px" @change="search">
            <el-option label="5 星" :value="5" />
            <el-option label="4 星" :value="4" />
            <el-option label="3 星及以下" :value="3" />
          </el-select>
          <el-input v-model="query.keyword" placeholder="评价内容关键词" clearable style="width:240px" @keyup.enter="search" />
          <el-button type="primary" @click="search">查询</el-button>
        </div>
        <el-table :data="rows" v-loading="loading">
          <el-table-column prop="orderNo" label="订单号" min-width="160" />
          <el-table-column label="客户 / 阿姨" min-width="140">
            <template #default="{ row }">
              <div class="cell-title">{{ row.customerName }}</div>
              <div class="cell-sub">阿姨 {{ row.housekeeperName }}</div>
            </template>
          </el-table-column>
          <el-table-column label="评分" min-width="110">
            <template #default="{ row }">
              <span class="stars">{{ starHtml(row.star) }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="content" label="评价内容" min-width="240" show-overflow-tooltip />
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
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useTable } from '../composables/useTable'
import { reviewApi } from '../api'
import { starHtml, fmtShort } from '../utils/format'

const { rows, total, loading, query, load, search, onSizeChange, onPageChange } =
  useTable(reviewApi.list, { star: '', keyword: '' })

const dist = ref({})

function pct(v) {
  const totalAll = dist.value.total || 1
  return Math.round((v / totalAll) * 100)
}

onMounted(async () => {
  load()
  const res = await reviewApi.distribution()
  dist.value = res.data || {}
})
</script>
