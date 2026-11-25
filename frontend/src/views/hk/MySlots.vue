<template>
  <div class="nurse-app">
    <div class="card">
      <div class="filters">
        <el-date-picker v-model="month" type="month" value-format="YYYY-MM" style="width:200px" @change="load" />
        <el-button type="primary" @click="dlg = true">+ 新增可服务时段</el-button>
        <div class="spacer" />
        <span class="tag ok">空闲 {{ freeCount }}</span>
        <span class="tag warn" style="margin-left:8px">已约 {{ busyCount }}</span>
      </div>

      <div style="display:grid;grid-template-columns:repeat(7,1fr);gap:10px" v-loading="loading">
        <div v-for="d in days" :key="d.date"
             style="border:1px solid var(--line);border-radius:10px;padding:10px;min-height:88px">
          <div style="font-size:12px;color:var(--text-muted)">{{ d.date.slice(5) }}</div>
          <div v-for="s in d.slots" :key="s.id" style="margin-top:6px">
            <span class="tag" :class="s.status === 1 ? 'warn' : 'ok'" style="font-size:11px">
              {{ s.startTime.slice(0, 5) }}-{{ s.endTime.slice(0, 5) }}
            </span>
            <div v-if="s.orderId" class="cell-sub" style="font-size:11px">{{ s.orderNo || '已约' }}</div>
          </div>
          <div v-if="!d.slots.length" style="font-size:11.5px;color:#B9BEC1;margin-top:8px">无档期</div>
        </div>
      </div>
    </div>

    <el-dialog v-model="dlg" title="新增可服务时段" width="480px">
      <el-form label-width="80px">
        <el-form-item label="日期" required>
          <el-date-picker v-model="form.dates" type="dates" value-format="YYYY-MM-DD" placeholder="可多选" style="width:100%" />
        </el-form-item>
        <el-form-item label="时段">
          <el-time-picker v-model="form.range" is-range format="HH:mm" value-format="HH:mm" style="width:100%" />
        </el-form-item>
        <el-form-item label="提示"><span class="hint">已存在的相同时段会自动跳过</span></el-form-item>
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
import { ElMessage } from 'element-plus'
import { housekeeperApi } from '../../api'

const me = ref({})
const month = ref(new Date().toISOString().slice(0, 7))
const slots = ref([])
const loading = ref(false)
const dlg = ref(false)
const form = reactive({ dates: [], range: ['08:00', '12:00'] })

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
  loading.value = true
  try {
    const res = await housekeeperApi.calendar(me.value.id, month.value)
    slots.value = res.data || []
  } finally {
    loading.value = false
  }
}

async function save() {
  if (!form.dates.length) {
    ElMessage.warning('请选择日期')
    return
  }
  const res = await housekeeperApi.addSlot(me.value.id, {
    dates: form.dates, startTime: form.range[0], endTime: form.range[1]
  })
  ElMessage.success(`已新增 ${res.data} 个时段`)
  dlg.value = false
  load()
}

onMounted(async () => {
  const res = await housekeeperApi.mine()
  me.value = res.data || {}
  load()
})
</script>
