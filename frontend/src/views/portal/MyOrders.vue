<template>
  <div class="wrap" style="padding-top:24px">
    <div class="sec-head" style="margin:0 0 12px">
      <h3>我的订单</h3>
      <span class="hint">服务完成后可评价、申请换人或发起投诉</span>
      <div style="margin-left:auto;display:flex;gap:8px">
        <el-select v-model="query.status" placeholder="订单状态" clearable style="width:200px" @change="search">
          <el-option v-for="(v, k) in ORDER_STATUS" :key="k" :label="v.text" :value="Number(k)" />
        </el-select>
        <el-button type="primary" @click="$router.push('/portal/create')">+ 新建预约</el-button>
      </div>
    </div>

    <div v-if="!rows.length && !loading" class="card" style="padding:40px 0">
      <el-empty :image-size="90" description="还没有订单，去首页选一项服务吧">
        <el-button type="primary" @click="$router.push('/portal/home')">去找服务</el-button>
      </el-empty>
    </div>

    <div v-for="o in rows" :key="o.id" class="ocard">
      <div class="ohead">
        <span class="ono">{{ o.orderNo }}</span>
        <StatusTag :value="o.status" :map="ORDER_STATUS" />
        <span class="hint" style="margin-left:auto">{{ fmtShort(o.createTime) }} 下单</span>
      </div>

      <div class="obody">
        <div class="othumb">
          <img :src="coverOf(o.serviceType)" :alt="`${o.serviceType}服务`" />
        </div>
        <div style="flex:1;min-width:0">
          <div style="display:flex;align-items:baseline;gap:10px">
            <b style="font-size:15.5px">{{ o.serviceType }}</b>
            <span class="hint">{{ o.duration }} 小时 · {{ money(o.amount) }}</span>
          </div>
          <div class="cell-sub" style="margin-top:6px">
            {{ fmtDate(o.appointDate) }} {{ (o.appointStart || '').slice(0, 5) }} · {{ o.address }}
          </div>
          <div class="cell-sub" style="margin-top:4px">
            服务阿姨：
            <template v-if="o.housekeeperName">
              <b style="color:#1F2A28">{{ o.housekeeperName }}</b>
              <span class="hint">（信用 {{ o.creditScore }} 分 · {{ o.housekeeperPhone }}）</span>
            </template>
            <span v-else class="hint">等待派单员匹配</span>
          </div>
          <div v-if="o.remark" class="cell-sub" style="margin-top:4px">备注：{{ o.remark }}</div>
          <div v-if="o.cancelReason" class="cell-sub" style="margin-top:4px;color:#C4453C">取消原因：{{ o.cancelReason }}</div>
        </div>
        <div class="oact">
          <el-button v-if="o.status === 0 || o.status === 1" size="small" @click="cancel(o)">取消订单</el-button>
          <el-button v-if="o.status === 1 || o.status === 2" size="small" type="warning" plain @click="openChange(o)">申请换人</el-button>
          <el-button v-if="o.status === 3" size="small" type="primary" :disabled="o.reviewed" @click="openReview(o)">
            {{ o.reviewed ? '已评价' : '去评价' }}
          </el-button>
          <el-button v-if="o.status === 3" size="small" type="danger" plain @click="openComplaint(o)">投诉</el-button>
          <el-button size="small" text @click="detail(o)">订单详情</el-button>
        </div>
      </div>
    </div>

    <div class="pager" v-if="rows.length">
      <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                     :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
                     @size-change="onSizeChange" @current-change="onPageChange" />
    </div>

    <!-- 评价 -->
    <el-dialog v-model="reviewVisible" title="评价本次服务" width="520px">
      <div class="hint" style="margin-bottom:10px">{{ reviewForm.orderLabel }}</div>
      <el-form label-width="72px">
        <el-form-item label="评分" required>
          <el-rate v-model="reviewForm.star" :max="5" show-score score-template="{value} 星" />
        </el-form-item>
        <el-form-item label="标签">
          <el-checkbox-group v-model="reviewForm.tags">
            <el-checkbox v-for="t in reviewTags" :key="t" :value="t" :label="t" />
          </el-checkbox-group>
        </el-form-item>
        <el-form-item label="评价内容">
          <el-input v-model="reviewForm.content" type="textarea" :rows="3" maxlength="150" show-word-limit
                    placeholder="说说阿姨的服务态度、清洁效果等" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitReview">提交评价</el-button>
      </template>
    </el-dialog>

    <!-- 换人 -->
    <el-dialog v-model="changeVisible" title="申请更换阿姨" width="500px">
      <el-form label-width="82px">
        <el-form-item label="订单">
          <span>{{ changeForm.orderLabel }}</span>
        </el-form-item>
        <el-form-item label="换人原因" required>
          <el-input v-model="changeForm.reason" type="textarea" :rows="3" maxlength="120" show-word-limit
                    placeholder="如：阿姨临时有事无法上门 / 服务内容与约定不一致" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="changeVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitChange">提交申请</el-button>
      </template>
    </el-dialog>

    <!-- 投诉 -->
    <el-dialog v-model="complaintVisible" title="发起投诉" width="520px">
      <el-form label-width="82px">
        <el-form-item label="订单">
          <span>{{ complaintForm.orderLabel }}</span>
        </el-form-item>
        <el-form-item label="投诉类型">
          <el-select v-model="complaintForm.type" style="width:220px">
            <el-option v-for="t in complaintTypes" :key="t" :label="t" :value="t" />
          </el-select>
        </el-form-item>
        <el-form-item label="问题描述" required>
          <el-input v-model="complaintForm.content" type="textarea" :rows="4" maxlength="200" show-word-limit
                    placeholder="请描述具体问题，至少 5 个字，投诉成立将扣除阿姨 10 分信用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="complaintVisible = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="submitComplaint">提交投诉</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import StatusTag from '../../components/StatusTag.vue'
import { useTable } from '../../composables/useTable'
import { changeApi, complaintApi, dictApi, orderApi, reviewApi } from '../../api'
import { ORDER_STATUS, money, fmtDate, fmtShort } from '../../utils/format'

const router = useRouter()
const { rows, total, loading, query, load, search, onSizeChange, onPageChange } =
  useTable(orderApi.list, { status: '' })

const submitting = ref(false)
const reviewVisible = ref(false)
const changeVisible = ref(false)
const complaintVisible = ref(false)
const reviewTags = ref([])
const complaintTypes = ref([])

const reviewForm = reactive({ orderId: null, orderLabel: '', star: 5, tags: [], content: '' })
const changeForm = reactive({ orderId: null, orderLabel: '', reason: '' })
const complaintForm = reactive({ orderId: null, orderLabel: '', type: '服务态度', content: '' })

function coverOf(type) {
  const map = {
    日常保洁: '/uploads/seed/service/01.jpg',
    育儿看护: '/uploads/seed/service/02.jpg',
    老人陪护: '/uploads/seed/service/03.jpg',
    做饭钟点: '/uploads/seed/service/04.jpg'
  }
  return map[type] || '/uploads/seed/service/01.jpg'
}

function labelOf(o) {
  return `${o.orderNo} · ${o.serviceType} · ${fmtDate(o.appointDate)} ${(o.appointStart || '').slice(0, 5)}`
}

async function detail(o) {
  await ElMessageBox.alert(
    `<div style="line-height:2;font-size:13px">
      <div>订单号：${o.orderNo}</div>
      <div>服务类型：${o.serviceType}（${o.duration} 小时）</div>
      <div>预约时间：${fmtDate(o.appointDate)} ${(o.appointStart || '').slice(0, 5)}</div>
      <div>服务地址：${o.address}</div>
      <div>服务阿姨：${o.housekeeperName || '待匹配'}</div>
      <div>订单金额：${money(o.amount)}</div>
      <div>当前状态：${ORDER_STATUS[o.status]?.text || '-'}</div>
    </div>`,
    '订单详情',
    { dangerouslyUseHTMLString: true, confirmButtonText: '知道了' }
  )
}

async function cancel(o) {
  await ElMessageBox.confirm('取消后该时段档期会释放给其他客户，确认取消？', '取消订单', { type: 'warning' })
  const { value } = await ElMessageBox.prompt('请填写取消原因', '取消订单', {
    inputPlaceholder: '如：临时有事改期',
    inputValidator: (v) => (v && v.trim().length >= 2 ? true : '请至少填写 2 个字')
  })
  await orderApi.cancel(o.id, value)
  ElMessage.success('订单已取消')
  await load()
}

function openReview(o) {
  reviewForm.orderId = o.id
  reviewForm.orderLabel = labelOf(o)
  reviewForm.star = 5
  reviewForm.tags = []
  reviewForm.content = ''
  reviewVisible.value = true
}

async function submitReview() {
  submitting.value = true
  try {
    await reviewApi.submit({
      orderId: reviewForm.orderId,
      star: reviewForm.star,
      tags: reviewForm.tags.join(','),
      content: reviewForm.content
    })
    ElMessage.success(reviewForm.star >= 4 ? '评价已提交，阿姨信用分 +2' : '评价已提交，阿姨信用分 -5')
    reviewVisible.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

function openChange(o) {
  changeForm.orderId = o.id
  changeForm.orderLabel = labelOf(o)
  changeForm.reason = ''
  changeVisible.value = true
}

async function submitChange() {
  if (changeForm.reason.trim().length < 5) {
    ElMessage.warning('请说明换人原因（至少 5 个字）')
    return
  }
  submitting.value = true
  try {
    await changeApi.submit({ orderId: changeForm.orderId, reason: changeForm.reason })
    ElMessage.success('换人申请已提交，派单员会尽快重新匹配')
    changeVisible.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

function openComplaint(o) {
  complaintForm.orderId = o.id
  complaintForm.orderLabel = labelOf(o)
  complaintForm.type = complaintTypes.value[0] || '服务态度'
  complaintForm.content = ''
  complaintVisible.value = true
}

async function submitComplaint() {
  if (complaintForm.content.trim().length < 5) {
    ElMessage.warning('请描述具体问题（至少 5 个字）')
    return
  }
  submitting.value = true
  try {
    await complaintApi.submit({
      orderId: complaintForm.orderId,
      type: complaintForm.type,
      content: complaintForm.content
    })
    ElMessage.success('投诉已提交，可在「投诉建议」查看处理进度')
    complaintVisible.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  await load()
  const [a, b] = await Promise.all([dictApi.get('review_tag'), dictApi.get('complaint_type')])
  reviewTags.value = (a.data || []).map((x) => x.label || x.value || x)
  complaintTypes.value = (b.data || []).map((x) => x.label || x.value || x)
})
</script>

<style scoped>
.sec-head{display:flex;align-items:baseline;gap:10px}
.sec-head h3{font-size:18px;margin:0}
.ocard{background:#fff;border-radius:16px;box-shadow:0 2px 8px rgba(35,40,43,.06);margin-bottom:14px;overflow:hidden}
.ohead{display:flex;align-items:center;gap:10px;padding:12px 18px;border-bottom:1px solid var(--line);background:#FBFCFB}
.ono{font-size:13px;color:var(--text-sub);letter-spacing:.3px}
.obody{display:flex;gap:16px;padding:16px 18px;align-items:flex-start}
.othumb{width:104px;height:78px;flex:0 0 104px;border-radius:10px;overflow:hidden;background:#EEF3F1}
.othumb img{width:100%;height:100%;object-fit:cover;display:block}
.oact{display:flex;flex-direction:column;gap:8px;align-items:flex-end;min-width:104px}
.oact .el-button{margin-left:0!important}
</style>
