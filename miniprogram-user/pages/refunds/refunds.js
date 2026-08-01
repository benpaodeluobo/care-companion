const req = require('../../utils/request.js')

function statusLabel(s) {
  if (s === 0) return '待审核'
  if (s === 1) return '已通过'
  if (s === 2) return '已拒绝'
  if (s === 3) return '已完成'
  if (s === 4) return '退款失败'
  return '未知'
}

Page({
  data: { list: [], loaded: false },
  onShow() {
    if (!wx.getStorageSync('user_token')) {
      wx.redirectTo({ url: '/pages/login/login' })
      return
    }
    this.load()
  },
  async onPullDownRefresh() {
    await this.load()
    wx.stopPullDownRefresh()
  },
  async load() {
    try {
      const rows = await req.get('/client/refund/list')
      const list = (rows || []).map((r) => ({
        ...r,
        orderNoText: r.orderNo ? '订单 ' + r.orderNo : '订单 #' + r.orderId,
        amountStr: r.amount != null ? Number(r.amount).toFixed(2) : '0.00',
        statusLabel: statusLabel(r.status),
        timeText: r.createTime ? String(r.createTime) : ''
      }))
      this.setData({ list, loaded: true })
    } catch (_) {
      this.setData({ loaded: true })
    }
  }
})
