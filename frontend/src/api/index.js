import request from './request'

/** 认证与个人中心 */
export const authApi = {
  login: (data) => request.post('/auth/login', data),
  logout: () => request.post('/auth/logout'),
  profile: () => request.get('/auth/profile'),
  updateProfile: (data) => request.put('/auth/profile', data),
  password: (data) => request.put('/auth/password', data),
  menus: () => request.get('/auth/menus')
}

/** 阿姨档案 */
export const housekeeperApi = {
  list: (params) => request.get('/housekeeper/list', { params }),
  options: () => request.get('/housekeeper/options'),
  detail: (id) => request.get(`/housekeeper/${id}`),
  mine: () => request.get('/housekeeper/mine'),
  create: (data) => request.post('/housekeeper', data),
  update: (id, data) => request.put(`/housekeeper/${id}`, data),
  audit: (id, data) => request.put(`/housekeeper/${id}/audit`, data),
  status: (id, status) => request.put(`/housekeeper/${id}/status`, { status }),
  calendar: (id, month) => request.get(`/housekeeper/${id}/calendar`, { params: { month } }),
  addSlot: (id, data) => request.post(`/housekeeper/${id}/calendar`, data),
  deleteSlot: (slotId) => request.delete(`/housekeeper/slot/${slotId}`)
}

/** 智能派单 */
export const dispatchApi = {
  match: (params) => request.get('/dispatch/match', { params })
}

/** 订单 */
export const orderApi = {
  list: (params) => request.get('/order/list', { params }),
  detail: (id) => request.get(`/order/${id}`),
  create: (data) => request.post('/order', data),
  assign: (id, data) => request.put(`/order/${id}/assign`, data),
  checkin: (id, data) => request.post(`/order/${id}/checkin`, data),
  checkout: (id, data) => request.post(`/order/${id}/checkout`, data),
  cancel: (id, reason) => request.put(`/order/${id}/cancel`, { reason }),
  complete: (id) => request.put(`/order/${id}/complete`),
  timeline: (id) => request.get(`/order/${id}/timeline`)
}

/** 打卡记录 */
export const serviceLogApi = {
  list: (params) => request.get('/servicelog/list', { params }),
  byOrder: (orderId) => request.get(`/servicelog/order/${orderId}`),
  note: (id, note) => request.put(`/servicelog/${id}/abnormal`, { note })
}

/** 信用与申诉 */
export const creditApi = {
  list: (params) => request.get('/credit/list', { params }),
  distribution: () => request.get('/credit/distribution'),
  adjust: (data) => request.post('/credit/adjust', data),
  appeals: (params) => request.get('/credit/appeal/list', { params }),
  appeal: (data) => request.post('/credit/appeal', data),
  handle: (id, data) => request.put(`/credit/appeal/${id}/handle`, data)
}

/** 评价 */
export const reviewApi = {
  list: (params) => request.get('/review/list', { params }),
  distribution: () => request.get('/review/distribution'),
  submit: (data) => request.post('/review', data)
}

/** 投诉 */
export const complaintApi = {
  list: (params) => request.get('/complaint/list', { params }),
  submit: (data) => request.post('/complaint', data),
  handle: (id, data) => request.put(`/complaint/${id}/handle`, data)
}

/** 换人 */
export const changeApi = {
  list: (params) => request.get('/change/list', { params }),
  submit: (data) => request.post('/change', data),
  handle: (id, data) => request.put(`/change/${id}/handle`, data)
}

/** 结算 */
export const settlementApi = {
  list: (params) => request.get('/settlement/list', { params }),
  generate: (month) => request.post('/settlement/generate', { month }),
  settle: (id) => request.put(`/settlement/${id}/settle`)
}

/** 统计 */
export const statApi = {
  overview: () => request.get('/stat/overview'),
  dashboard: () => request.get('/stat/dashboard'),
  order: (month) => request.get('/stat/order', { params: { month } }),
  months: () => request.get('/stat/months')
}

/** 公告 */
export const noticeApi = {
  list: (params) => request.get('/notice/list', { params }),
  latest: () => request.get('/notice/latest'),
  save: (data) => request.post('/notice', data),
  publish: (id, status) => request.put(`/notice/${id}/publish`, { status })
}

/** 系统管理 */
export const systemApi = {
  users: (params) => request.get('/system/users', { params }),
  saveUser: (data) => request.post('/system/users', data),
  toggleUser: (id, status) => request.put(`/system/users/${id}/status`, { status }),
  resetPwd: (id, password) => request.put(`/system/users/${id}/reset`, { password }),
  roles: () => request.get('/system/roles'),
  menus: (assignable = 1) => request.get('/system/menus', { params: { assignable } }),
  assignMenus: (id, menuIds) => request.put(`/system/roles/${id}/menus`, { menuIds }),
  logs: (params) => request.get('/system/logs', { params }),
  prices: () => request.get('/system/prices'),
  savePrice: (data) => request.post('/system/prices', data)
}

/** 字典 */
export const dictApi = {
  get: (type) => request.get(`/dict/${type}`)
}

/** 上传 */
export const fileApi = {
  upload: (file, bizType = 'common') => {
    const fd = new FormData()
    fd.append('file', file)
    fd.append('bizType', bizType)
    return request.post('/file/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
  }
}
