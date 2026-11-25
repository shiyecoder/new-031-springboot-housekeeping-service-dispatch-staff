<template>
  <div class="nurse-app">
    <div class="nurse-top">
      <div style="flex:1">
        <div class="big">我的评价</div>
        <div class="cell-sub">客户在服务完成后对本次上门服务打分，好评 +2 分信用，差评 -5 分信用。</div>
      </div>
      <div style="display:flex;gap:26px;text-align:center">
        <div>
          <div style="font-size:26px;font-weight:700;color:#E08C3A">{{ dist.avg || 0 }}</div>
          <div class="hint">平均分</div>
        </div>
        <div>
          <div style="font-size:26px;font-weight:700">{{ dist.total || 0 }}</div>
          <div class="hint">累计评价</div>
        </div>
        <div>
          <div style="font-size:26px;font-weight:700;color:#2E8B57">{{ goodRate }}%</div>
          <div class="hint">好评率</div>
        </div>
      </div>
    </div>

    <div style="display:grid;grid-template-columns:1fr 300px;gap:16px">
      <div class="card">
        <div class="filters">
          <el-select v-model="query.star" placeholder="星级" clearable style="width:200px" @change="search">
            <el-option v-for="s in [5, 4, 3, 2, 1]" :key="s" :label="`${s} 星`" :value="s" />
          </el-select>
          <el-button type="primary" @click="search">查询</el-button>
        </div>

        <div v-if="!rows.length && !loading" style="padding:16px 0">
          <el-empty :image-size="70" description="还没有收到评价" />
        </div>
        <div v-for="r in rows" :key="r.id" class="rv">
          <div style="display:flex;align-items:center;gap:10px">
            <div class="star" v-html="starHtml(r.star)" />
            <b style="font-size:13.5px">{{ r.customerName }}</b>
            <span class="hint">{{ r.serviceType }}</span>
            <span class="hint" style="margin-left:auto">{{ fmtShort(r.createTime) }}</span>
          </div>
          <div style="font-size:13.5px;color:#1F2A28;margin-top:8px;line-height:1.7">{{ r.content || '客户未填写文字评价' }}</div>
          <div style="display:flex;gap:6px;margin-top:8px" v-if="r.tags">
            <el-tag v-for="t in String(r.tags).split(',')" :key="t" size="small" effect="plain" type="success">{{ t }}</el-tag>
          </div>
          <div class="hint" style="margin-top:6px">订单 {{ r.orderNo }}</div>
        </div>

        <div class="pager">
          <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                         :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
                         @size-change="onSizeChange" @current-change="onPageChange" />
        </div>
      </div>

      <div class="card">
        <div class="card-head"><h3>星级分布</h3></div>
        <ChartBox :option="distOption" height="220px" />
        <div class="hint" style="margin-top:8px;line-height:1.7">
          4 星及以上计为好评，会提升信用分并提高后续派单权重。
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import ChartBox from '../../components/ChartBox.vue'
import { useTable } from '../../composables/useTable'
import { reviewApi } from '../../api'
import { fmtShort, starHtml } from '../../utils/format'

const { rows, total, loading, query, load, search, onSizeChange, onPageChange } =
  useTable(reviewApi.list, { star: '' })

const dist = ref({})
const bars = ref([])

// 后端 distribution 是平台全量口径，阿姨端只统计自己名下的评价
const myAll = ref([])

const goodRate = computed(() => {
  const totalCount = myAll.value.length
  if (!totalCount) return 0
  const good = myAll.value.filter((r) => Number(r.star) >= 4).length
  return Math.round((good / totalCount) * 100)
})

const distOption = computed(() => ({
  grid: { left: 4, right: 10, top: 10, bottom: 2, containLabel: true },
  xAxis: { type: 'value', splitLine: { lineStyle: { color: '#F1EEE7' } }, axisLabel: { fontSize: 11, color: '#6B7378' } },
  yAxis: { type: 'category', data: bars.value.map((b) => `${b.label} 星`), axisLabel: { fontSize: 11, color: '#6B7378' } },
  series: [{
    type: 'bar', barMaxWidth: 16, data: bars.value.map((b) => b.value),
    itemStyle: { borderRadius: [2, 5, 5, 2], color: '#E08C3A' },
    label: { show: true, position: 'right', fontSize: 11, color: '#6B7378' }
  }]
}))

async function loadMine() {
  const res = await reviewApi.list({ page: 1, size: 100 })
  myAll.value = res.data?.records || []
  const count = [0, 0, 0, 0, 0, 0]
  let sum = 0
  myAll.value.forEach((r) => {
    const s = Number(r.star) || 5
    count[s]++
    sum += s
  })
  dist.value = {
    total: myAll.value.length,
    avg: myAll.value.length ? Math.round((sum / myAll.value.length) * 10) / 10 : 0
  }
  bars.value = [5, 4, 3, 2, 1].map((s) => ({ label: s, value: count[s] }))
}

onMounted(async () => {
  await Promise.all([load(), loadMine()])
})
</script>

<style scoped>
.rv{border-bottom:1px dashed var(--line);padding:14px 0}
.rv:last-of-type{border-bottom:none}
.star{color:#E08C3A;font-size:13px;letter-spacing:1px}
</style>
