<template>
  <div class="nurse-app">
    <div class="nurse-top">
      <div style="flex:1">
        <div class="big">上下户打卡</div>
        <div class="cell-sub">上户打卡后订单进入「服务中」，离户打卡自动结算实际工时；定位与服务地址偏差超过 500 米需填写异常说明。</div>
      </div>
      <el-tag type="warning" effect="plain">当前待打卡 {{ pending.length }} 单</el-tag>
    </div>

    <div style="display:grid;grid-template-columns:1fr 1.15fr;gap:16px">
      <!-- 左：待打卡订单 -->
      <div class="card">
        <div class="card-head"><h3>待打卡任务</h3><span class="sub">仅显示已派单与服务中的订单</span></div>
        <div v-if="!pending.length" style="padding:14px 0">
          <el-empty :image-size="70" description="暂无待打卡订单" />
        </div>
        <div v-for="o in pending" :key="o.id" class="task" :class="{ on: current && current.id === o.id }" @click="pick(o)">
          <div class="task-l">
            <div class="t1">{{ (o.appointStart || '').slice(0, 5) }}</div>
            <div class="hint">{{ o.duration }}h</div>
          </div>
          <div style="flex:1">
            <div style="display:flex;align-items:center;gap:8px">
              <b>{{ o.serviceType }}</b>
              <StatusTag :value="o.status" :map="ORDER_STATUS" />
            </div>
            <div class="cell-sub">{{ o.customerName }} · {{ o.address }}</div>
            <div class="cell-sub">{{ fmtDate(o.appointDate) }} · {{ o.orderNo }}</div>
          </div>
          <el-icon class="go"><ArrowRight /></el-icon>
        </div>
      </div>

      <!-- 右：打卡面板 -->
      <div class="card">
        <div class="card-head">
          <h3>{{ current ? '打卡信息确认' : '请选择左侧任务' }}</h3>
          <span class="sub" v-if="current">{{ current.status === 1 ? '上户打卡' : '离户打卡' }}</span>
        </div>

        <el-empty v-if="!current" :image-size="80" description="从左侧选择一条待打卡订单" />

        <template v-else>
          <div class="kv">
            <div><span class="k">服务地址</span><span class="v">{{ current.address }}</span></div>
            <div><span class="k">客户联系</span><span class="v">{{ current.customerName }} {{ current.customerPhone }}</span></div>
            <div><span class="k">预约时间</span><span class="v">{{ fmtDate(current.appointDate) }} {{ (current.appointStart || '').slice(0, 5) }}</span></div>
            <div><span class="k">订单金额</span><span class="v">{{ money(current.amount) }}</span></div>
          </div>

          <el-form label-width="92px" style="margin-top:14px">
            <el-form-item label="现场位置">
              <el-input v-model="form.location" placeholder="默认取服务地址，可填写门牌或楼栋" />
            </el-form-item>
            <el-form-item label="定位偏差">
              <el-slider v-model="form.offsetMeters" :min="0" :max="900" :step="50" style="flex:1;margin-right:14px" />
              <span class="hint" style="width:72px;text-align:right">{{ form.offsetMeters }} 米</span>
            </el-form-item>
            <el-form-item label=" " v-if="form.offsetMeters > 500">
              <div class="warn-box">
                模拟定位偏差 {{ form.offsetMeters }} 米，已超过 500 米阈值，提交时必须填写异常说明。
              </div>
            </el-form-item>
            <el-form-item label="异常说明" :required="form.offsetMeters > 500">
              <el-input v-model="form.note" type="textarea" :rows="2" maxlength="120" show-word-limit
                        placeholder="如：小区门禁未开，先在物业门口打卡" />
            </el-form-item>
            <el-form-item label="现场照片">
              <div style="display:flex;gap:12px">
                <div class="shot">
                  <div class="shot-t">服务前</div>
                  <img :src="form.beforePhoto" alt="服务前照片" />
                  <el-upload :show-file-list="false" :http-request="(o) => upload(o, 'beforePhoto')" accept="image/*">
                    <el-button size="small" text type="primary">更换</el-button>
                  </el-upload>
                </div>
                <div class="shot">
                  <div class="shot-t">服务后</div>
                  <img :src="form.afterPhoto" alt="服务后照片" />
                  <el-upload :show-file-list="false" :http-request="(o) => upload(o, 'afterPhoto')" accept="image/*">
                    <el-button size="small" text type="primary">更换</el-button>
                  </el-upload>
                </div>
              </div>
            </el-form-item>
          </el-form>

          <div v-if="lastResult" class="result">
            <el-icon><CircleCheck /></el-icon>
            打卡成功：定位偏差 {{ lastResult.distanceMeters }} 米，
            {{ lastResult.abnormal ? '已标记为异常打卡（待人工复核）' : '定位校验通过' }}
          </div>

          <div style="display:flex;gap:10px;margin-top:10px">
            <el-button v-if="current.status === 1" type="primary" :loading="submitting" @click="doCheckin">确认上户打卡</el-button>
            <el-button v-else type="success" :loading="submitting" @click="doCheckout">确认离户打卡</el-button>
            <el-button @click="$router.push('/hk/orders')">查看全部订单</el-button>
          </div>
        </template>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import StatusTag from '../../components/StatusTag.vue'
import { fileApi, orderApi } from '../../api'
import { ORDER_STATUS, money, fmtDate } from '../../utils/format'

const pending = ref([])
const current = ref(null)
const submitting = ref(false)
const lastResult = ref(null)

const form = reactive({
  location: '',
  offsetMeters: 0,
  note: '',
  beforePhoto: '/uploads/seed/service/01.jpg',
  afterPhoto: '/uploads/seed/service/02.jpg'
})

async function load() {
  // 阿姨端订单接口已按当前账号收口，这里只保留可打卡的两类状态
  const res = await orderApi.list({ page: 1, size: 100 })
  const all = res.data?.records || []
  pending.value = all.filter((o) => o.status === 1 || o.status === 2)
  if (!current.value && pending.value.length) pick(pending.value[0])
}

function pick(o) {
  current.value = o
  lastResult.value = null
  form.location = o.address
  form.offsetMeters = 0
  form.note = ''
}

async function upload(option, key) {
  try {
    const res = await fileApi.upload(option.file, 'service')
    form[key] = res.data.url
    ElMessage.success('照片已上传')
  } catch (e) {
    // 上传失败时保留原图，由全局拦截器提示
  }
}

async function doCheckin() {
  if (form.offsetMeters > 500 && !form.note.trim()) {
    ElMessage.warning('定位偏差超过 500 米，请填写异常说明')
    return
  }
  submitting.value = true
  try {
    const res = await orderApi.checkin(current.value.id, {
      location: form.location,
      offsetMeters: form.offsetMeters,
      note: form.note,
      beforePhoto: form.beforePhoto,
      afterPhoto: form.afterPhoto
    })
    lastResult.value = res.data
    ElMessage.success('上户打卡成功')
    await load()
    const hit = pending.value.find((o) => o.id === current.value.id)
    if (hit) pick(hit)
  } finally {
    submitting.value = false
  }
}

async function doCheckout() {
  submitting.value = true
  try {
    const res = await orderApi.checkout(current.value.id, {
      beforePhoto: form.beforePhoto,
      afterPhoto: form.afterPhoto
    })
    ElMessage.success(`离户打卡成功，本次实际工时 ${res.data.actualHours} 小时`)
    current.value = null
    await load()
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.task{display:flex;align-items:center;gap:12px;border:1px solid var(--line);border-radius:12px;padding:12px;margin-bottom:10px;cursor:pointer;transition:.15s}
.task:hover{border-color:#0F7A6A;background:#F7FBF9}
.task.on{border-color:#0F7A6A;background:#EFF8F5;box-shadow:0 0 0 2px rgba(15,122,106,.08)}
.task-l{width:58px;text-align:center;border-right:1px dashed var(--line);padding-right:10px}
.t1{font-size:15px;font-weight:600;color:#0F7A6A}
.go{color:#B9C2C0}
.kv{display:grid;grid-template-columns:1fr 1fr;gap:8px 18px;background:#F7F9F8;border-radius:10px;padding:12px 14px}
.kv>div{display:flex;gap:8px;font-size:13px}
.kv .k{color:#6B7378;width:66px;flex:0 0 66px}
.kv .v{color:#1F2A28;flex:1}
.warn-box{background:#FDF3E7;color:#A8641F;border:1px solid #F3DCC0;border-radius:8px;padding:8px 12px;font-size:12.5px;line-height:1.6}
.shot{width:150px;text-align:center;border:1px solid var(--line);border-radius:10px;padding:6px}
.shot-t{font-size:12px;color:#6B7378;margin-bottom:4px}
.shot img{width:100%;height:88px;object-fit:cover;border-radius:6px}
.result{display:flex;align-items:center;gap:8px;background:#EFF8F5;border:1px solid #CDE8E0;color:#0F7A6A;border-radius:10px;padding:10px 14px;font-size:13px;margin-top:6px}
</style>
