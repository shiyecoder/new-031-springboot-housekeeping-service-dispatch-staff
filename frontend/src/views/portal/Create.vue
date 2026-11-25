<template>
  <div class="wrap" style="padding-top:24px">
    <div class="sec-head" style="margin-top:0">
      <h3>预约上门服务</h3>
      <span class="hint">提交后由派单员在 30 分钟内匹配阿姨，匹配结果会短信通知</span>
    </div>

    <div style="display:grid;grid-template-columns:1fr 340px;gap:18px;margin-top:12px">
      <div class="card">
        <el-form :model="form" label-width="96px" style="max-width:100%">
          <el-form-item label="服务类型" required>
            <el-radio-group v-model="form.serviceType" @change="onTypeChange">
              <el-radio-button v-for="s in services" :key="s.serviceType" :value="s.serviceType">
                {{ s.serviceType }}
              </el-radio-button>
            </el-radio-group>
          </el-form-item>

          <el-form-item label="预约日期" required>
            <el-date-picker v-model="form.appointDate" type="date" value-format="YYYY-MM-DD"
                            placeholder="选择上门日期" style="width:240px"
                            :disabled-date="(d) => d.getTime() < Date.now() - 86400000" />
            <span class="hint" style="margin-left:12px">最早可预约今天</span>
          </el-form-item>

          <el-form-item label="上门时间" required>
            <el-time-select v-model="form.appointStart" start="07:00" step="00:30" end="19:00"
                            placeholder="选择时间" style="width:240px" />
            <span class="hint" style="margin-left:12px">阿姨会在该时间前后 15 分钟到达</span>
          </el-form-item>

          <el-form-item label="服务时长" required>
            <el-input-number v-model="form.duration" :min="minHours" :max="12" :step="1" />
            <span class="hint" style="margin-left:12px">该服务 {{ minHours }} 小时起订</span>
          </el-form-item>

          <el-form-item label="服务地址" required>
            <el-input v-model="form.address" maxlength="80" show-word-limit
                      placeholder="如：杭州市西湖区文三路 100 号 3 幢 501 室" />
            <div class="hint" style="margin-top:4px">地址越完整，阿姨打卡定位校验越准确</div>
          </el-form-item>

          <el-form-item label="指定阿姨">
            <el-select v-model="form.housekeeperId" placeholder="不指定则由平台智能匹配" clearable filterable
                       style="width:340px">
              <el-option v-for="h in housekeepers" :key="h.id"
                         :label="`${h.name}（信用 ${h.creditScore} 分 · ${h.serviceArea}）`" :value="h.id" />
            </el-select>
            <div class="hint" style="margin-top:4px">指定后仍以阿姨档期为准，无档期时派单员会推荐同等级阿姨</div>
          </el-form-item>

          <el-form-item label="备注说明">
            <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="150" show-word-limit
                      placeholder="如：家中有宠物、需要自带吸尘器、老人行动不便需要搀扶" />
          </el-form-item>
        </el-form>
      </div>

      <div>
        <div class="card">
          <div class="card-head"><h3>费用明细</h3><span class="sub">下单即锁价</span></div>
          <div class="fee">
            <span>服务单价</span>
            <b>{{ money(rule.unitPrice) }} / 小时</b>
          </div>
          <div class="fee">
            <span>服务时长</span>
            <b>{{ form.duration }} 小时</b>
          </div>
          <div class="fee">
            <span>金额小计</span>
            <b>{{ money(total) }}</b>
          </div>
          <div class="fee">
            <span>上门交通</span>
            <b style="color:#2E8B57">平台承担</b>
          </div>
          <div class="fee total">
            <span>应付合计</span>
            <b>{{ money(total) }}</b>
          </div>
          <div class="hint" style="margin-top:10px;line-height:1.7">
            线下服务完成后由平台按月结算，本页面不涉及在线支付。
          </div>
          <el-button type="primary" size="large" style="width:100%;margin-top:14px" :loading="submitting" @click="submit">
            提交预约
          </el-button>
        </div>

        <div class="card" style="margin-top:14px">
          <div class="card-head"><h3>预约须知</h3></div>
          <ul class="tips">
            <li>阿姨上户与离户各打卡一次，实际工时以打卡为准。</li>
            <li>服务开始前 2 小时可免费取消，之后取消需说明原因。</li>
            <li>对服务不满意可在订单详情提交换人申请或投诉。</li>
            <li>服务完成后 7 天内可评价，评价直接影响阿姨信用分。</li>
          </ul>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { dictApi, housekeeperApi, orderApi } from '../../api'
import { money } from '../../utils/format'

const route = useRoute()
const router = useRouter()
const services = ref([])
const housekeepers = ref([])
const submitting = ref(false)

const form = reactive({
  serviceType: '',
  appointDate: '',
  appointStart: '09:00',
  duration: 4,
  address: '',
  housekeeperId: null,
  remark: ''
})

const rule = computed(() => services.value.find((s) => s.serviceType === form.serviceType) || {})
const minHours = computed(() => Number(rule.value.minHours || 2))
const total = computed(() => Number(rule.value.unitPrice || 0) * Number(form.duration || 0))

function onTypeChange() {
  if (form.duration < minHours.value) form.duration = minHours.value
}

async function submit() {
  if (!form.serviceType) return ElMessage.warning('请选择服务类型')
  if (!form.appointDate) return ElMessage.warning('请选择预约日期')
  if (!form.address || form.address.length < 6) return ElMessage.warning('请填写完整的服务地址')

  const chosen = housekeepers.value.find((h) => h.id === form.housekeeperId)
  const remark = chosen ? `【希望由 ${chosen.name} 服务】${form.remark || ''}` : form.remark

  submitting.value = true
  try {
    const res = await orderApi.create({
      serviceType: form.serviceType,
      appointDate: form.appointDate,
      appointStart: form.appointStart,
      duration: form.duration,
      address: form.address,
      remark
    })
    await ElMessageBox.alert(
      `订单 ${res.data.orderNo} 已提交，金额 ${money(res.data.amount)}。派单员会在 30 分钟内完成阿姨匹配。`,
      '预约成功',
      { confirmButtonText: '查看订单' }
    )
    router.push('/portal/orders')
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  const [a, b] = await Promise.all([
    dictApi.get('service_type'),
    housekeeperApi.list({ page: 1, size: 50 })
  ])
  // 字典接口对 service_type 返回的是价格规则（label=服务名 + 单价 + 起订时长）
  services.value = (a.data || []).map((x) => ({
    serviceType: x.label || x.value,
    unitPrice: Number(x.unitPrice || 0),
    minHours: Number(x.minHours || 2),
    remark: x.remark || ''
  }))
  housekeepers.value = b.data?.records || []

  // 从首页带过来的筛选条件
  form.serviceType = String(route.query.type || services.value[0]?.serviceType || '')
  form.appointDate = String(route.query.date || '')
  form.duration = Number(route.query.duration || minHours.value) || 4
  if (route.query.housekeeperId) form.housekeeperId = Number(route.query.housekeeperId)
  onTypeChange()
})
</script>

<style scoped>
.sec-head{display:flex;align-items:baseline;gap:10px}
.sec-head h3{font-size:18px;margin:0}
.fee{display:flex;justify-content:space-between;font-size:13.5px;padding:9px 0;border-bottom:1px dashed var(--line);color:var(--text-sub)}
.fee b{color:var(--text);font-weight:600}
.fee.total{border-bottom:none;padding-top:14px;font-size:14px}
.fee.total b{color:var(--brand);font-size:22px}
.tips{margin:0;padding-left:18px;font-size:12.8px;color:var(--text-sub);line-height:2}
</style>
