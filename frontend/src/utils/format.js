/**
 * 全局时间格式化与状态字典。
 * 说明：后端 Jackson 已统一输出 yyyy-MM-dd HH:mm:ss，前端只做展示层容错。
 */
const pad = (n) => String(n).padStart(2, '0')

/** yyyy-MM-dd HH:mm:ss */
export function fmtDateTime(v) {
  if (!v) return ''
  const d = typeof v === 'string' ? new Date(v.replace(/-/g, '/')) : new Date(v)
  if (isNaN(d.getTime())) return String(v)
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

/** yyyy-MM-dd */
export function fmtDate(v) {
  if (!v) return ''
  if (typeof v === 'string' && v.length >= 10) return v.slice(0, 10)
  const d = new Date(v)
  if (isNaN(d.getTime())) return String(v)
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

/** MM-dd HH:mm：列表里节省宽度 */
export function fmtShort(v) {
  const s = fmtDateTime(v)
  return s ? s.slice(5, 16) : ''
}

/** HH:mm：打卡时间 */
export function fmtTime(v) {
  const s = fmtDateTime(v)
  return s ? s.slice(11, 16) : ''
}

/** 相对时间：刚刚 / 3 小时前 / 2 天前 */
export function fmtFromNow(v) {
  if (!v) return ''
  const t = new Date(String(v).replace(/-/g, '/')).getTime()
  if (isNaN(t)) return ''
  const diff = Date.now() - t
  if (diff < 60_000) return '刚刚'
  if (diff < 3_600_000) return `${Math.floor(diff / 60_000)} 分钟前`
  if (diff < 86_400_000) return `${Math.floor(diff / 3_600_000)} 小时前`
  return `${Math.floor(diff / 86_400_000)} 天前`
}

/** 金额：¥12,800.00 */
export function money(v, digits = 2) {
  if (v === null || v === undefined || v === '') return '¥0.00'
  const n = Number(v)
  if (isNaN(n)) return String(v)
  return '¥' + n.toFixed(digits).replace(/\B(?=(\d{3})+(?!\d))/g, ',')
}

/** 金额不带符号 */
export function amount(v) {
  return money(v).replace('¥', '')
}

/** 信用分色阶：≥90 绿、70-89 主色、60-69 橙、<60 红 */
export function creditColor(score) {
  const n = Number(score)
  if (isNaN(n)) return '#6B7378'
  if (n >= 90) return '#2E8B57'
  if (n >= 70) return '#0F7A6A'
  if (n >= 60) return '#A8661F'
  return '#C4453C'
}

/** 订单状态：0 待派单 1 已派单 2 服务中 3 已完成 4 已取消 */
export const ORDER_STATUS = {
  0: { text: '待派单', cls: 'warn' },
  1: { text: '已派单', cls: 'info' },
  2: { text: '服务中', cls: 'brand' },
  3: { text: '已完成', cls: 'ok' },
  4: { text: '已取消', cls: 'bad' }
}

/** 阿姨状态：0 待审核 1 可派单 2 服务中 3 暂停 */
export const HK_STATUS = {
  0: { text: '待审核', cls: 'warn' },
  1: { text: '可派单', cls: 'ok' },
  2: { text: '服务中', cls: 'brand' },
  3: { text: '暂停派单', cls: 'bad' }
}

/** 档期状态 */
export const SLOT_STATUS = {
  0: { text: '空闲', cls: 'ok' },
  1: { text: '已约', cls: 'warn' }
}

/** 投诉状态 */
export const COMPLAINT_STATUS = {
  0: { text: '待处理', cls: 'bad' },
  1: { text: '处理中', cls: 'warn' },
  2: { text: '已关闭', cls: 'ok' }
}

/** 申诉状态 */
export const APPEAL_STATUS = {
  0: { text: '待复核', cls: 'warn' },
  1: { text: '已通过', cls: 'ok' },
  2: { text: '已驳回', cls: '' }
}

/** 换人状态 */
export const CHANGE_STATUS = {
  0: { text: '待处理', cls: 'bad' },
  1: { text: '处理中', cls: 'warn' },
  2: { text: '已换人', cls: 'ok' },
  3: { text: '已驳回', cls: '' }
}

/** 结算状态 */
export const SETTLE_STATUS = {
  0: { text: '待结算', cls: 'warn' },
  1: { text: '已结算', cls: 'ok' },
  2: { text: '暂停结算', cls: 'bad' }
}

/** 信用变动类型 */
export const CREDIT_TYPE = {
  1: { text: '好评加分', cls: 'ok' },
  2: { text: '差评扣分', cls: 'bad' },
  3: { text: '投诉扣分', cls: 'bad' },
  4: { text: '爽约扣分', cls: 'bad' },
  5: { text: '申诉恢复', cls: 'ok' }
}

/** 公告状态 */
export const NOTICE_STATUS = {
  0: { text: '草稿', cls: 'warn' },
  1: { text: '已发布', cls: 'ok' },
  2: { text: '已下线', cls: '' }
}

/** 星级展示：实心 + 空心 */
export function starHtml(star) {
  const n = Math.round(Number(star) || 0)
  return '★'.repeat(n) + '☆'.repeat(Math.max(0, 5 - n))
}
