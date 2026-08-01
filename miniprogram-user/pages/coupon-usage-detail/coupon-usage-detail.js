const req = require('../../utils/request.js')

function fmt(v) {
  if (v == null || v === '') return '—'
  if (typeof v === 'string') return v.replace('T', ' ').slice(0, 19)
  return String(v)
}

Page({
  data: {
    id: 0,
    loaded: false,
    detail: {},
    uc: {},
    coupon: {},
    order: {},
    grabTime: '',
    usedTime: '',
    serviceTime: ''
  },
  onLoad(q) {
    this.setData({ id: Number(q.id) || 0 })
    this.load()
  },
  async load() {
    try {
      const detail = await req.get('/client/coupon/usage/detail/' + this.data.id)
      const uc = detail.userCoupon || {}
      const coupon = detail.coupon || {}
      const order = detail.order || {}
      this.setData({
        loaded: true,
        detail,
        uc,
        coupon,
        order,
        grabTime: fmt(uc.grabTime),
        usedTime: fmt(uc.usedTime),
        serviceTime: fmt(order.serviceTime)
      })
    } catch (_) {
      this.setData({ loaded: true })
    }
  },
  goOrder() {
    const id = this.data.order.id
    if (!id) return
    wx.navigateTo({ url: '/pages/order-detail/order-detail?id=' + id })
  }
})
