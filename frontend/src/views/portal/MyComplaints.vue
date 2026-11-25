<template>
  <div class="wrap" style="padding-top:24px">
    <div class="sec-head" style="margin:0 0 12px">
      <h3>投诉建议</h3>
      <span class="hint">投诉需在服务完成后 7 天内发起，投诉成立将扣除阿姨 10 分信用</span>
    </div>

    <div style="display:grid;grid-template-columns:1fr 320px;gap:18px">
      <div>
        <div v-if="!rows.length && !loading" class="card" style="padding:36px 0">
          <el-empty :image-size="90" description="没有投诉记录，服务都很顺利">
            <el-button type="primary" @click="$router.push('/portal/orders')">去我的订单</el-button>
          </el-empty>
        </div>

        <div v-for="c in rows" :key="c.id" class="ccard">
          <div class="chead">
            <el-tag size="small" effect="plain" :type="c.type === '其他' ? 'info' : 'warning'">{{ c.type }}</el-tag>
            <span class="hint">{{ c.orderNo }}</span>
            <StatusTag :value="c.status" :map="COMPLAINT_STATUS" style="margin-left:auto" />
          </div>
          <div class="cbody">{{ c.content }}</div>
          <div class="cell-sub" style="margin-top:8px">
            服务阿姨：{{ c.housekeeperName }} · 提交时间 {{ fmtShort(c.createTime) }}
          </div>
          <div v-if="c.result" class="creply">
            <b>平台回复（{{ fmtShort(c.handleTime) }}）</b>
            <div style="margin-top:4px;line-height:1.7">{{ c.result }}</div>
          </div>
          <div v-else class="hint" style="margin-top:8px">平台将在 2 小时内联系您核实情况</div>
        </div>

        <div class="pager" v-if="rows.length">
          <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                         :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
                         @size-change="onSizeChange" @current-change="onPageChange" />
        </div>
      </div>

      <div>
        <div class="card">
          <div class="card-head"><h3>投诉处理流程</h3></div>
          <div v-for="(s, i) in steps" :key="s.t" class="step">
            <div class="sno">{{ i + 1 }}</div>
            <div>
              <b style="font-size:13.5px">{{ s.t }}</b>
              <div class="cell-sub" style="margin-top:3px;line-height:1.7">{{ s.d }}</div>
            </div>
          </div>
        </div>

        <div class="card" style="margin-top:14px">
          <div class="card-head"><h3>常见问题</h3></div>
          <el-collapse>
            <el-collapse-item v-for="f in faqs" :key="f.q" :title="f.q">
              <div class="cell-sub" style="line-height:1.8">{{ f.a }}</div>
            </el-collapse-item>
          </el-collapse>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted } from 'vue'
import StatusTag from '../../components/StatusTag.vue'
import { useTable } from '../../composables/useTable'
import { complaintApi } from '../../api'
import { COMPLAINT_STATUS, fmtShort } from '../../utils/format'

const { rows, total, loading, query, load, onSizeChange, onPageChange } = useTable(complaintApi.list, {})

const steps = [
  { t: '提交投诉', d: '在订单详情选择「投诉」，填写问题类型与具体描述。' },
  { t: '平台核实', d: '派单员 2 小时内电话联系双方，核对打卡记录与现场照片。' },
  { t: '给出结论', d: '投诉成立扣除阿姨 10 分信用分，并在订单标记处理结果。' },
  { t: '补偿方案', d: '视情况安排补做或减免费用，未完成服务全额不计费。' }
]

const faqs = [
  { q: '什么情况下可以投诉？', a: '服务内容与约定不符、卫生质量不达标、阿姨迟到超过 30 分钟或爽约未到，均可在服务完成后发起投诉。' },
  { q: '投诉会影响阿姨后续接单吗？', a: '会影响。投诉成立扣 10 分信用，信用分低于 60 分自动暂停派单，需提交申诉并通过复核才能恢复。' },
  { q: '服务还没开始能取消吗？', a: '可以。开始前 2 小时取消不产生费用，之后取消需在订单里填写原因，档期会释放给其他客户。' },
  { q: '投错了想撤回怎么办？', a: '在平台给出结论前联系派单员说明情况即可撤回，已关闭的投诉不可修改。' }
]

onMounted(load)
</script>

<style scoped>
.sec-head{display:flex;align-items:baseline;gap:10px}
.sec-head h3{font-size:18px;margin:0}
.ccard{background:#fff;border-radius:14px;box-shadow:0 2px 8px rgba(35,40,43,.06);padding:16px 18px;margin-bottom:12px}
.chead{display:flex;align-items:center;gap:10px}
.cbody{font-size:13.5px;line-height:1.8;color:#1F2A28;margin-top:10px}
.creply{background:#F7F9F8;border-left:3px solid var(--brand);border-radius:0 8px 8px 0;padding:10px 14px;margin-top:10px;font-size:13px}
.step{display:flex;gap:10px;padding:10px 0;border-bottom:1px dashed var(--line)}
.step:last-of-type{border-bottom:none}
.sno{width:22px;height:22px;flex:0 0 22px;border-radius:50%;background:var(--brand-soft);color:var(--brand);font-size:12px;font-weight:600;display:flex;align-items:center;justify-content:center}
</style>
