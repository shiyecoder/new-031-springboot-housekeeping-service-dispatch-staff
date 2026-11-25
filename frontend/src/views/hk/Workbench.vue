<template>
  <div class="nurse-app" v-loading="loading">
    <div class="nurse-top">
      <img :src="me.photo || '/uploads/seed/housekeeper/01.jpg'" class="avatar-sm" style="width:64px;height:64px" alt="档案照" />
      <div style="flex:1">
        <div style="display:flex;align-items:center;gap:10px">
          <div class="big">{{ me.name }}</div>
          <span class="tag" :class="me.status === 1 ? 'ok' : me.status === 2 ? 'brand' : 'bad'">
            {{ me.status === 1 ? '可接单' : me.status === 2 ? '服务中' : '暂停派单' }}
          </span>
        </div>
        <div class="cell-sub">{{ me.skills }} · 从业 {{ me.experienceYears }} 年 · {{ me.serviceArea }}</div>
      </div>
      <div style="text-align:center">
        <div style="font-size:30px;font-weight:700" :style="{ color: creditColor(me.creditScore) }">{{ me.creditScore }}</div>
        <div class="hint">信用分</div>
      </div>
    </div>

    <div class="stats" style="margin-bottom:16px">
      <div class="stat"><div class="ic"><el-icon><Tickets /></el-icon></div>
        <div><div class="v">{{ todayOrders.length }}<small>单</small></div><div class="k">今日安排</div></div></div>
      <div class="stat"><div class="ic g"><el-icon><CircleCheck /></el-icon></div>
        <div><div class="v">{{ doneCount }}<small>单</small></div><div class="k">累计完成</div></div></div>
      <div class="stat"><div class="ic y"><el-icon><Wallet /></el-icon></div>
        <div><div class="v">{{ money(totalAmount) }}</div><div class="k">累计服务金额</div></div></div>
      <div class="stat"><div class="ic b"><el-icon><Star /></el-icon></div>
        <div><div class="v">{{ avgStar || 0 }}<small>分</small></div><div class="k">平均评分</div></div></div>
    </div>

    <div class="card">
      <div class="card-head"><h3>今日与近期安排</h3><span class="sub">上户前记得打卡，超距会被标记异常</span></div>
      <div v-if="!todayOrders.length" style="padding:16px 0">
        <el-empty :image-size="70" description="今天没有安排，可在「我的档期」补充可服务时段" />
      </div>
      <div v-for="o in todayOrders" :key="o.id"
           style="display:flex;align-items:center;gap:14px;border:1px solid var(--line);border-radius:12px;padding:14px;margin-bottom:10px">
        <div style="width:74px;text-align:center">
          <div style="font-size:16px;font-weight:600">{{ (o.appointStart || '').slice(0, 5) }}</div>
          <div class="hint">{{ o.duration }} 小时</div>
        </div>
        <div style="flex:1">
          <div style="display:flex;align-items:center;gap:8px">
            <b>{{ o.serviceType }}</b>
            <StatusTag :value="o.status" :map="ORDER_STATUS" />
          </div>
          <div class="cell-sub">{{ o.customerName }} · {{ o.address }}</div>
        </div>
        <el-button v-if="o.status === 1" type="primary" @click="$router.push('/hk/checkin')">去打卡</el-button>
        <el-button v-else-if="o.status === 2" type="success" @click="$router.push('/hk/checkin')">离户打卡</el-button>
        <el-button v-else @click="$router.push('/hk/orders')">查看</el-button>
      </div>
    </div>

    <div class="card" style="margin-top:16px">
      <div class="card-head"><h3>平台公告</h3></div>
      <div v-for="n in notices" :key="n.id" style="padding:10px 0;border-bottom:1px dashed var(--line)">
        <div style="display:flex;align-items:center;gap:8px">
          <b style="font-size:13.5px">{{ n.title }}</b>
          <span class="hint">{{ fmtDate(n.publishAt) }}</span>
        </div>
        <div class="cell-sub" style="margin-top:4px">{{ n.content }}</div>
      </div>
      <el-empty v-if="!notices.length" :image-size="60" description="暂无公告" />
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import StatusTag from '../../components/StatusTag.vue'
import { housekeeperApi, orderApi, reviewApi, noticeApi } from '../../api'
import { ORDER_STATUS, money, fmtDate, creditColor } from '../../utils/format'

const me = ref({})
const orders = ref([])
const notices = ref([])
const myReviews = ref([])
const loading = ref(false)

const today = new Date().toISOString().slice(0, 10)
const todayOrders = computed(() => orders.value.filter((o) => o.appointDate === today || o.status === 2).slice(0, 5))
const doneCount = computed(() => orders.value.filter((o) => o.status === 3).length)
const totalAmount = computed(() => orders.value
  .filter((o) => o.status === 3)
  .reduce((s, o) => s + Number(o.amount || 0), 0))
// 平均评分只看自己收到的评价，平台全量口径对阿姨没有意义
const avgStar = computed(() => {
  const list = myReviews.value
  if (!list.length) return 0
  return Math.round((list.reduce((s, r) => s + Number(r.star || 0), 0) / list.length) * 10) / 10
})

onMounted(async () => {
  loading.value = true
  try {
    const [a, b, c, d] = await Promise.all([
      housekeeperApi.mine(),
      orderApi.list({ page: 1, size: 100 }),
      reviewApi.list({ page: 1, size: 100 }),
      noticeApi.latest()
    ])
    me.value = a.data || {}
    orders.value = b.data?.records || []
    myReviews.value = c.data?.records || []
    notices.value = d.data || []
  } finally {
    loading.value = false
  }
})
</script>
