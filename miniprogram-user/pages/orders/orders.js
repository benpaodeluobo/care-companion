const req = require('../../utils/request.js')

const TABS = [
  { v: null, l: '全部' },
  { v: 0, l: '待付款' },
  { v: 1, l: '待抢单' },
  { v: 2, l: '派单中' },
  { v: 3, l: '待服务' },
  { v: 4, l: '服务中' },
  { v: 5, l: '已完成' },
  { v: 6, l: '已取消' }
]

function displayOrderNo(item) {
  const raw = item && item.orderNo != null ? String(item.orderNo).trim() : ''
  if (!raw || raw.toLowerCase() === 'undefined' || raw.toLowerCase() === 'null') {
    return '#' + (item && item.id != null ? item.id : '-')
  }
  return raw
}

Page({
  data: {
    tabs: TABS,
    tabIndex: 0,
    list: [],
    page: 1,
    finished: false,
    loading: false
  },
  onShow() {
    if (!wx.getStorageSync('user_token')) {
      wx.redirectTo({ url: '/pages/login/login' })
      return
    }
    const tb = this.getTabBar && this.getTabBar()
    if (tb && tb.setData) tb.setData({ selected: 2 })
    const pref = wx.getStorageSync('user_orders_tab')
    if (pref !== '' && pref != null) {
      wx.removeStorageSync('user_orders_tab')
      const t = Number(pref)
      if (!isNaN(t) && t >= 0 && t < TABS.length) {
        this.setData({ tabIndex: t, list: [], page: 1, finished: false }, () => this.loadMore())
        return
      }
    }
    this.reset()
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
  async loadMore() {
    if (this.data.finished || this.data.loading) return
    this.setData({ loading: true })
    try {
      const st = TABS[this.data.tabIndex].v
      const params = { page: this.data.page, size: 20 }
      if (st !== null && st !== undefined) params.status = st
      const d = await req.get('/client/order/page', params)
      const rec = (d.records || []).map((x) => ({ ...x, displayNo: displayOrderNo(x) }))
      this.setData({
        list: this.data.list.concat(rec),
        page: this.data.page + 1,
        finished: !rec.length || rec.length < 20
      })
    } finally {
      this.setData({ loading: false })
    }
  },
  goDetail(e) {
    const id = e.currentTarget.dataset.id
    wx.navigateTo({ url: '/pages/order-detail/order-detail?id=' + id })
  }
})
