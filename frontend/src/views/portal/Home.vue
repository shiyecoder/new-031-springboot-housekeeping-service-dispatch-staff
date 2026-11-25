<template>
  <div>
    <div class="wrap">
      <div class="hero">
        <div class="glow" />
        <h1>今天想请一位阿姨上门，做什么？</h1>
        <p>阿姨档案、健康证、信用分全部公开可查，服务过程打卡留痕，不满意可申请换人。</p>

        <div class="searchbar">
          <div class="f">
            <span class="ic"><el-icon><Brush /></el-icon></span>
            <div style="flex:1">
              <span>服务类型</span>
              <el-select v-model="pick.type" placeholder="请选择" style="width:100%">
                <el-option v-for="s in services" :key="s.serviceType"
                           :label="`${s.serviceType}（${money(s.unitPrice)}/小时）`" :value="s.serviceType" />
              </el-select>
            </div>
          </div>
          <div class="f">
            <span class="ic"><el-icon><Calendar /></el-icon></span>
            <div style="flex:1">
              <span>上门日期</span>
              <el-date-picker v-model="pick.date" type="date" value-format="YYYY-MM-DD" placeholder="选择日期"
                              style="width:100%" :disabled-date="(d) => d.getTime() < Date.now() - 86400000" />
            </div>
          </div>
          <div class="f">
            <span class="ic"><el-icon><Clock /></el-icon></span>
            <div style="flex:1">
              <span>服务时长</span>
              <el-select v-model="pick.duration" placeholder="选择" style="width:100%">
                <el-option v-for="h in hourOptions" :key="h" :label="`${h} 小时`" :value="h" />
              </el-select>
            </div>
          </div>
          <el-button type="primary" style="height:48px;padding:0 30px" @click="goCreate">立即预约</el-button>
        </div>
      </div>

      <div class="chips">
        <span class="hint" style="margin-right:6px">热门服务</span>
        <div class="chip" :class="{ on: !pick.type }" @click="pick.type = ''">全部</div>
        <div v-for="s in services" :key="s.serviceType" class="chip" :class="{ on: pick.type === s.serviceType }"
             @click="pick.type = s.serviceType">
          {{ s.serviceType }}
        </div>
      </div>

      <!-- 服务类型卡片 -->
      <div class="svc-grid">
        <div v-for="s in shownServices" :key="s.serviceType" class="svc">
          <img :src="coverOf(s.serviceType)" :alt="`${s.serviceType}服务配图`" />
          <div class="svc-in">
            <div style="display:flex;align-items:baseline;gap:8px">
              <b>{{ s.serviceType }}</b>
              <span class="hint">{{ s.minHours }} 小时起订</span>
            </div>
            <div class="cell-sub" style="margin-top:4px">{{ s.remark }}</div>
            <div class="svc-ft">
              <div class="pr">{{ money(s.unitPrice) }}<small>/小时</small></div>
              <el-button type="primary" plain size="small" @click="quickBook(s)">去预约</el-button>
            </div>
          </div>
        </div>
      </div>

      <!-- 推荐阿姨 -->
      <div class="sec-head">
        <h3>信用分靠前的阿姨</h3>
        <span class="hint">来自在岗阿姨档案，可直接指定派单</span>
      </div>
      <div class="nurse-grid">
        <div v-for="h in topHousekeepers" :key="h.id" class="ncard">
          <div class="ph">
            <img :src="h.photo || '/uploads/seed/housekeeper/01.jpg'" :alt="`${h.name} 档案照`" />
            <span class="lv">{{ h.experienceYears }} 年经验</span>
          </div>
          <div class="info">
            <div class="nm">
              <b>{{ h.name }}</b>
              <span>{{ h.serviceArea }}</span>
            </div>
            <div class="sc">
              <el-icon style="color:#E08C3A"><StarFilled /></el-icon>
              信用分 <b>{{ h.creditScore }}</b>
              <span class="hint">· 完成 {{ h.doneOrders }} 单</span>
            </div>
            <div class="tg">
              <el-tag v-for="k in (h.skillList || []).slice(0, 3)" :key="k" size="small" effect="plain">{{ k }}</el-tag>
            </div>
            <div class="ft">
              <div class="pr">{{ money(avgPrice) }}<small>/小时起</small></div>
              <el-button size="small" type="primary" @click="bookWith(h)">预约她</el-button>
            </div>
          </div>
        </div>
      </div>

      <!-- 保障说明 -->
      <div class="sec-head"><h3>平台怎么保障服务质量</h3></div>
      <div class="guarantee">
        <div v-for="g in guarantees" :key="g.t" class="gitem">
          <div class="gico"><el-icon><component :is="g.icon" /></el-icon></div>
          <div>
            <b>{{ g.t }}</b>
            <div class="cell-sub" style="margin-top:4px;line-height:1.7">{{ g.d }}</div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { dictApi, housekeeperApi } from '../../api'
import { money } from '../../utils/format'

const router = useRouter()
const services = ref([])
const housekeepers = ref([])
const pick = reactive({ type: '', date: '', duration: 4 })

const hourOptions = computed(() => {
  const cur = services.value.find((s) => s.serviceType === pick.type)
  const min = cur ? Number(cur.minHours) : 2
  return Array.from({ length: Math.max(1, 10 - min + 1) }, (_, i) => min + i)
})

const shownServices = computed(() =>
  pick.type ? services.value.filter((s) => s.serviceType === pick.type) : services.value
)

const topHousekeepers = computed(() =>
  [...housekeepers.value]
    .filter((h) => h.status !== 3)
    .sort((a, b) => (b.creditScore || 0) - (a.creditScore || 0))
    .slice(0, 6)
)

const avgPrice = computed(() => {
  if (!services.value.length) return 0
  const sum = services.value.reduce((s, x) => s + Number(x.unitPrice || 0), 0)
  return Math.round(sum / services.value.length)
})

const guarantees = [
  { t: '上下户打卡留痕', icon: 'Location', d: '阿姨到户与服务结束各打卡一次，定位与预约地址偏差超过 500 米会自动标记异常并留档。' },
  { t: '信用分动态计分', icon: 'Star', d: '好评 +2、差评 -5、投诉成立 -10、爽约 -15，低于 60 分自动暂停派单并由平台复核。' },
  { t: '不满意可换人', icon: 'RefreshRight', d: '服务未达预期可在线提交换人申请，派单员 30 分钟内重新匹配同档期阿姨。' },
  { t: '按月结算可追溯', icon: 'Wallet', d: '每单完成即生成结算记录，平台按 15% 抽取服务费，账目在「我的订单」可查。' }
]

function coverOf(type) {
  const map = {
    日常保洁: '/uploads/seed/service/01.jpg',
    育儿看护: '/uploads/seed/service/02.jpg',
    老人陪护: '/uploads/seed/service/03.jpg',
    做饭钟点: '/uploads/seed/service/04.jpg'
  }
  return map[type] || '/uploads/seed/service/01.jpg'
}

function quickBook(s) {
  pick.type = s.serviceType
  pick.duration = Number(s.minHours)
  goCreate()
}

function bookWith(h) {
  router.push({ path: '/portal/create', query: { housekeeperId: h.id } })
}

function goCreate() {
  if (!pick.type) {
    ElMessage.warning('请先选择服务类型')
    return
  }
  router.push({
    path: '/portal/create',
    query: { type: pick.type, date: pick.date || '', duration: pick.duration }
  })
}

onMounted(async () => {
  const [a, b] = await Promise.all([
    dictApi.get('service_type'),
    housekeeperApi.list({ page: 1, size: 50 })
  ])
  // 字典接口对 service_type 返回的是价格规则（label=服务名 + 单价 + 起订时长），统一成页面字段名
  services.value = (a.data || []).map((x) => ({
    serviceType: x.label || x.value,
    unitPrice: Number(x.unitPrice || 0),
    minHours: Number(x.minHours || 2),
    remark: x.remark || ''
  }))
  housekeepers.value = b.data?.records || []
})
</script>

<style scoped>
.svc-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:18px;margin-top:16px}
.svc{background:#fff;border-radius:16px;overflow:hidden;box-shadow:0 2px 8px rgba(35,40,43,.06);transition:.18s}
.svc:hover{transform:translateY(-3px);box-shadow:0 8px 24px rgba(35,40,43,.1)}
.svc img{width:100%;height:132px;object-fit:cover;display:block}
.svc-in{padding:14px}
.svc-ft{display:flex;align-items:center;margin-top:12px;padding-top:10px;border-top:1px solid var(--line)}
.svc .pr{font-size:18px;font-weight:600;color:var(--brand)}
.svc .pr small{font-size:11px;color:var(--text-muted);font-weight:400}
.svc-ft .el-button{margin-left:auto}
.sec-head{display:flex;align-items:baseline;gap:10px;margin:30px 0 4px}
.sec-head h3{font-size:18px;margin:0}
.guarantee{display:grid;grid-template-columns:repeat(2,1fr);gap:14px;margin-top:14px}
.gitem{background:#fff;border-radius:14px;padding:16px;display:flex;gap:12px;box-shadow:0 2px 8px rgba(35,40,43,.05)}
.gico{width:38px;height:38px;flex:0 0 38px;border-radius:11px;background:var(--brand-soft);color:var(--brand);display:flex;align-items:center;justify-content:center;font-size:18px}
</style>
