<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-select v-model="hkId" placeholder="选择阿姨" filterable style="width:220px" @change="load">
          <el-option v-for="h in options" :key="h.id" :label="`${h.name}（信用 ${h.creditScore}）`" :value="h.id" />
        </el-select>
        <el-date-picker v-model="month" type="month" value-format="YYYY-MM" placeholder="选择月份" style="width:200px" @change="load" />
        <el-button type="primary" @click="load">查询</el-button>
        <div class="spacer" />
        <el-button type="primary" plain @click="dlg = true">+ 添加可服务时段</el-button>
      </div>

      <div class="card-head" style="margin:6px 0 12px">
        <h3>{{ month }} 档期</h3>
        <span class="sub">空闲 {{ freeCount }} 个时段 · 已约 {{ busyCount }} 个时段</span>
      </div>

      <div style="display:grid;grid-template-columns:repeat(7,1fr);gap:10px" v-loading="loading">
        <div v-for="d in days" :key="d.date"
             style="border:1px solid var(--line);border-radius:10px;padding:10px;min-height:96px;background:#fff">
          <div style="font-size:12px;color:var(--text-muted)">{{ d.date.slice(5) }}</div>
          <div v-for="s in d.slots" :key="s.id" style="margin-top:6px;display:flex;align-items:center;gap:6px">
            <span class="tag" :class="s.status === 1 ? 'warn' : 'ok'" style="font-size:11px">
              {{ s.startTime.slice(0, 5) }}-{{ s.endTime.slice(0, 5) }} {{ s.status === 1 ? '已约' : '空闲' }}
            </span>
            <el-button v-if="s.status === 0" link type="danger" size="small" @click="del(s)">删</el-button>
          </div>
          <div v-if="!d.slots.length" style="font-size:11.5px;color:#B9BEC1;margin-top:8px">无档期</div>
        </div>
      </div>
    </div>

    <el-dialog v-model="dlg" title="添加可服务时段" width="520px">
      <el-form label-width="96px">
        <el-form-item label="阿姨">
          <el-select v-model="form.hkId" filterable style="width:220px">
            <el-option v-for="h in options" :key="h.id" :label="h.name" :value="h.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="日期" required>
          <el-date-picker v-model="form.dates" type="dates" value-format="YYYY-MM-DD" placeholder="可多选日期" style="width:100%" />
        </el-form-item>
        <el-form-item label="时段">
          <el-time-picker v-model="form.range" is-range format="HH:mm" value-format="HH:mm" style="width:100%" />
        </el-form-item>
        <el-form-item label="说明">
          <span class="hint">已存在的相同时段会自动跳过，不会重复插入</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { housekeeperApi } from '../api'

const route = useRoute()
const options = ref([])
const hkId = ref(null)
const month = ref(new Date().toISOString().slice(0, 7))
const slots = ref([])
const loading = ref(false)
const dlg = ref(false)
const form = reactive({ hkId: null, dates: [], range: ['08:00', '12:00'] })

/** 把散装档期按日期聚合成月历格子 */
const days = computed(() => {
  const [y, m] = month.value.split('-').map(Number)
  const total = new Date(y, m, 0).getDate()
  const map = {}
  slots.value.forEach((s) => {
    const d = String(s.workDate).slice(0, 10)
    ;(map[d] = map[d] || []).push(s)
  })
  return Array.from({ length: total }, (_, i) => {
    const date = `${y}-${String(m).padStart(2, '0')}-${String(i + 1).padStart(2, '0')}`
    return { date, slots: (map[date] || []).sort((a, b) => a.startTime.localeCompare(b.startTime)) }
  })
})

const freeCount = computed(() => slots.value.filter((s) => s.status === 0).length)
const busyCount = computed(() => slots.value.filter((s) => s.status === 1).length)

async function load() {
  if (!hkId.value) return
  loading.value = true
  try {
    const res = await housekeeperApi.calendar(hkId.value, month.value)
    slots.value = res.data || []
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!form.hkId || !form.dates.length) {
    ElMessage.warning('请选择阿姨与日期')
    return
  }
  const res = await housekeeperApi.addSlot(form.hkId, {
    dates: form.dates, startTime: form.range[0], endTime: form.range[1]
  })
  ElMessage.success(`已新增 ${res.data} 个时段${res.data === 0 ? '（均已存在）' : ''}`)
  dlg.value = false
  hkId.value = form.hkId
  load()
}

async function del(s) {
  await ElMessageBox.confirm(`删除 ${s.workDate} ${s.startTime.slice(0, 5)}-${s.endTime.slice(0, 5)} 的空闲档期？`, '删除档期', { type: 'warning' })
  await housekeeperApi.deleteSlot(s.id)
  ElMessage.success('已删除')
  load()
}

onMounted(async () => {
  const res = await housekeeperApi.options()
  options.value = res.data || []
  const fromQuery = Number(route.query.hk)
  hkId.value = fromQuery || options.value[0]?.id || null
  form.hkId = hkId.value
  load()
})
</script>
