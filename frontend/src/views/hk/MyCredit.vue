<template>
  <div class="nurse-app">
    <div style="display:grid;grid-template-columns:340px 1fr;gap:16px">
      <!-- 左：信用分卡片 -->
      <div>
        <div class="card score-card">
          <div class="sc-label">当前信用分</div>
          <div class="sc-num" :style="{ color: creditColor(me.creditScore) }">{{ me.creditScore ?? '-' }}</div>
          <div class="sc-tag">
            <span class="tag" :class="level.cls">{{ level.text }}</span>
          </div>
          <div class="sc-bar">
            <div class="sc-bar-in" :style="{ width: Math.min(me.creditScore || 0, 100) + '%', background: creditColor(me.creditScore) }" />
            <i class="mark" style="left:60%">60</i>
          </div>
          <div class="hint" style="margin-top:22px;line-height:1.7">
            {{ me.creditScore >= 60 ? '信用分正常，可持续接单' : '信用分低于 60 分，已暂停派单，可申诉恢复' }}
          </div>
        </div>

        <div class="card" style="margin-top:16px">
          <div class="card-head"><h3>计分规则</h3></div>
          <div class="rule" v-for="r in rules" :key="r.label">
            <span>{{ r.label }}</span>
            <b :style="{ color: r.value > 0 ? '#2E8B57' : '#C4453C' }">{{ r.value > 0 ? '+' : '' }}{{ r.value }}</b>
          </div>
          <div class="hint" style="margin-top:10px;line-height:1.7">信用分低于 60 分自动暂停派单，申诉通过后按原分值恢复。</div>
        </div>
      </div>

      <!-- 右：流水 + 申诉 -->
      <div class="card">
        <div class="filters">
          <el-select v-model="query.type" placeholder="变动类型" clearable style="width:200px" @change="search">
            <el-option v-for="(v, k) in CREDIT_TYPE" :key="k" :label="v.text" :value="Number(k)" />
          </el-select>
          <el-button type="primary" @click="search">查询</el-button>
          <div class="spacer" />
          <el-button @click="appealVisible = true">提交扣分申诉</el-button>
        </div>

        <el-table :data="rows" v-loading="loading" max-height="420">
          <el-table-column label="类型" min-width="110">
            <template #default="{ row }"><StatusTag :value="row.type" :map="CREDIT_TYPE" /></template>
          </el-table-column>
          <el-table-column label="变动" min-width="76">
            <template #default="{ row }">
              <b :style="{ color: row.scoreChange > 0 ? '#2E8B57' : '#C4453C' }">
                {{ row.scoreChange > 0 ? '+' : '' }}{{ row.scoreChange }}
              </b>
            </template>
          </el-table-column>
          <el-table-column prop="reason" label="原因" min-width="230" show-overflow-tooltip />
          <el-table-column label="变动后" min-width="76">
            <template #default="{ row }"><b :style="{ color: creditColor(row.scoreAfter) }">{{ row.scoreAfter }}</b></template>
          </el-table-column>
          <el-table-column label="时间" min-width="132">
            <template #default="{ row }">{{ fmtShort(row.createTime) }}</template>
          </el-table-column>
          <el-table-column label="申诉" min-width="88" fixed="right">
            <template #default="{ row }">
              <el-tag v-if="row.appealed" size="small" type="info" effect="plain">已申诉</el-tag>
              <el-button v-else-if="row.scoreChange < 0" link type="primary" @click="openAppeal(row)">申诉</el-button>
              <span v-else class="hint">—</span>
            </template>
          </el-table-column>
        </el-table>
        <div class="pager">
          <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                         :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
                         @size-change="onSizeChange" @current-change="onPageChange" />
        </div>

        <div class="card-head" style="margin-top:20px">
          <h3>我的申诉记录</h3>
          <span class="sub">管理员复核后会在 1 个工作日内给出结论</span>
        </div>
        <el-table v-if="appeals.length" :data="appeals" size="small">
          <el-table-column label="原扣分" min-width="80">
            <template #default="{ row }"><b style="color:#C4453C">{{ row.scoreChange }}</b></template>
          </el-table-column>
          <el-table-column prop="recordReason" label="扣分原因" min-width="200" show-overflow-tooltip />
          <el-table-column prop="reason" label="申诉理由" min-width="220" show-overflow-tooltip />
          <el-table-column label="状态" min-width="96">
            <template #default="{ row }"><StatusTag :value="row.status" :map="APPEAL_STATUS" /></template>
          </el-table-column>
          <el-table-column prop="reply" label="复核意见" min-width="180" show-overflow-tooltip />
        </el-table>
        <el-empty v-if="!appeals.length" :image-size="60" description="还没有提交过申诉" />
      </div>
    </div>

    <el-dialog v-model="appealVisible" title="提交扣分申诉" width="520px">
      <el-form label-width="88px">
        <el-form-item label="扣分记录">
          <el-select v-model="appealForm.creditRecordId" placeholder="选择要申诉的扣分记录" filterable style="width:100%">
            <el-option v-for="r in deducts" :key="r.id"
                       :label="`${fmtShort(r.createTime)} ${r.scoreChange} 分 · ${r.reason}`" :value="r.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="申诉理由" required>
          <el-input v-model="appealForm.reason" type="textarea" :rows="4" maxlength="200" show-word-limit
                    placeholder="请说明当时情况，例如客户临时更改地址导致打卡偏差" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="appealVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAppeal">提交申诉</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import StatusTag from '../../components/StatusTag.vue'
import { useTable } from '../../composables/useTable'
import { creditApi, housekeeperApi } from '../../api'
import { CREDIT_TYPE, APPEAL_STATUS, fmtShort, creditColor } from '../../utils/format'

const { rows, total, loading, query, load, search, onSizeChange, onPageChange } =
  useTable(creditApi.list, { type: '' })

const me = ref({})
const appeals = ref([])
const deducts = ref([])
const appealVisible = ref(false)
const submitting = ref(false)
const appealForm = reactive({ creditRecordId: null, reason: '' })

const rules = [
  { label: '客户好评', value: 2 },
  { label: '客户差评', value: -5 },
  { label: '投诉成立', value: -10 },
  { label: '爽约未上户', value: -15 }
]

const level = computed(() => {
  const s = me.value.creditScore ?? 100
  if (s >= 90) return { text: '优秀 · 优先派单', cls: 'ok' }
  if (s >= 80) return { text: '良好', cls: 'ok' }
  if (s >= 60) return { text: '合格', cls: 'brand' }
  return { text: '暂停派单', cls: 'bad' }
})

async function loadAside() {
  const [a, b, c] = await Promise.all([
    housekeeperApi.mine(),
    creditApi.appeals({ page: 1, size: 20 }),
    creditApi.list({ page: 1, size: 100 })
  ])
  me.value = a.data || {}
  appeals.value = b.data?.records || []
  deducts.value = (c.data?.records || []).filter((r) => r.scoreChange < 0 && !r.appealed)
}

function openAppeal(row) {
  appealForm.creditRecordId = row.id
  appealForm.reason = ''
  appealVisible.value = true
}

async function submitAppeal() {
  if (!appealForm.creditRecordId) {
    ElMessage.warning('请选择要申诉的扣分记录')
    return
  }
  if (!appealForm.reason.trim()) {
    ElMessage.warning('请填写申诉理由')
    return
  }
  submitting.value = true
  try {
    await creditApi.appeal({ creditRecordId: appealForm.creditRecordId, reason: appealForm.reason })
    ElMessage.success('申诉已提交，等待管理员复核')
    appealVisible.value = false
    await loadAside()
    await load()
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await Promise.all([load(), loadAside()])
})
</script>

<style scoped>
.score-card{text-align:center;padding:26px 20px}
.sc-label{font-size:13px;color:#6B7378}
.sc-num{font-size:56px;font-weight:700;line-height:1.1;margin:6px 0}
.sc-tag{margin-bottom:16px}
.sc-bar{position:relative;height:10px;border-radius:6px;background:#EEEBE4;overflow:visible;margin:0 6px}
.sc-bar-in{height:10px;border-radius:6px;transition:.4s}
.sc-bar .mark{position:absolute;top:-16px;font-size:11px;color:#B0672B;font-style:normal;transform:translateX(-50%)}
.sc-bar:after{content:'';position:absolute;left:60%;top:-4px;width:1px;height:18px;background:#D8A06A}
.rule{display:flex;justify-content:space-between;font-size:13px;padding:7px 0;border-bottom:1px dashed var(--line)}
.rule:last-of-type{border-bottom:none}
</style>
