const req = require('../../utils/request.js')

const TABS = [
  { s: 3, l: '待服务' },
  { s: 4, l: '服务中' },
  { s: 5, l: '已完成' },
  { s: 6, l: '已取消' }
]

Page({
  data: { tabs: TABS, tabIndex: 0, list: [], page: 1, finished: false, loading: false, commissionRate: 0.75 },
  onShow() {
    if (!wx.getStorageSync('pv_token')) {
      wx.reLaunch({ url: '/pages/login/login' })
      return
    }
    this.loadRate();
    this.reset();
  },
  async onPullDownRefresh() {
    this.setData({ list: [], page: 1, finished: false, loading: false })
    await this.loadMore()
    wx.stopPullDownRefresh()
  },
  reset() {
    this.setData({ list: [], page: 1, finished: false })
    this.loadMore()
  },
  pickTab(e) {
    const i = Number(e.currentTarget.dataset.i)
    if (i === this.data.tabIndex) return
    this.setData({ tabIndex: i })
    this.reset()
  },
  onReachBottom() {
    this.loadMore()
  },
  async loadRate() {
    try {
      const p = await req.get('/provider/profile')
      this.setData({ commissionRate: Number(p.commissionRate) || 0.75 })
    } catch (_) {}
  },
  async loadMore() {
    if (this.data.finished || this.data.loading) return
    this.setData({ loading: true })
    try {
      const s = TABS[this.data.tabIndex].s
      const d = await req.get('/provider/order/page', { status: s, page: this.data.page, size: 20 })
      const r = (d.records || []).map(item => ({
        ...item,
        payAmount: ((item.totalAmount || item.payAmount) * this.data.commissionRate).toFixed(2)
      }))
      this.setData({
        list: this.data.list.concat(r),
        page: this.data.page + 1,
        finished: r.length < 20
      })
    } finally {
      this.setData({ loading: false })
    }
  },
  goDetail(e) {
    wx.navigateTo({ url: '/pages/order-detail/order-detail?id=' + e.currentTarget.dataset.id })
  }
})
