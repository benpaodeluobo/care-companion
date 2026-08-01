const req = require('../../utils/request.js')
const { fileFull } = require('../../utils/url.js')

const STATUS_ORDER = [0, 1, 2, 3, 4, 5, 6]

Page({
  data: {
    nick: '',
    phone: '',
    av: '我',
    avatarUrl: '',
    orderStats: { total: 0, byStatus: {}, pendingReviewCount: 0, statusLabels: {} },
    orderChips: [],
    couponStats: { total: 0, unused: 0, used: 0, expired: 0 },
    reviewStats: { pendingCount: 0, submittedCount: 0, avgScore: null },
    reviewAvg: '—'
  },
  onShow() {
    if (!wx.getStorageSync('user_token')) {
      wx.redirectTo({ url: '/pages/login/login' })
      return
    }
    const tb = this.getTabBar && this.getTabBar()
    if (tb && tb.setData) tb.setData({ selected: 3 })
    this.loadProfile()
    this.loadStats()
  },
  async loadProfile() {
    try {
      const u = await req.get('/client/profile')
      const nick = u.nickname || '用户'
      this.setData({
        nick,
        phone: u.phone || '',
        av: nick.length ? nick.charAt(0) : '我',
        avatarUrl: u.avatar ? fileFull(u.avatar) : ''
      })
    } catch (_) {}
  },
  async loadStats() {
    try {
      const [o, c, r] = await Promise.all([
        req.get('/client/order/stats'),
        req.get('/client/coupon/stats'),
        req.get('/client/review/stats')
      ])
      const byStatus = (o && o.byStatus) || {}
      const labels = (o && o.statusLabels) || {}
      const chips = STATUS_ORDER.map((code) => ({
        code,
        count: Number(byStatus[String(code)] != null ? byStatus[String(code)] : 0),
        label: labels[String(code)] || String(code),
        tabIndex: code + 1
      }))
      let reviewAvg = '—'
      if (r && r.avgScore != null && r.avgScore !== '') {
        reviewAvg = String(r.avgScore)
      }
      this.setData({
        orderStats: o || {},
        orderChips: chips,
        couponStats: c || {},
        reviewStats: r || {},
        reviewAvg
      })
    } catch (_) {
      this.setData({
        orderStats: { total: 0, byStatus: {}, pendingReviewCount: 0 },
        orderChips: [],
        couponStats: { total: 0, unused: 0, used: 0, expired: 0 },
        reviewStats: { pendingCount: 0, submittedCount: 0 },
        reviewAvg: '—'
      })
    }
  },
  goProfile() {
    wx.navigateTo({ url: '/pages/profile/profile' })
  },
  goOrdersTab(e) {
    const tab = Number(e.currentTarget.dataset.tab)
    if (isNaN(tab) || tab < 0) return
    wx.setStorageSync('user_orders_tab', tab)
    wx.switchTab({ url: '/pages/orders/orders' })
  },
  goCouponsMine() {
    wx.setStorageSync('user_coupons_tab', 1)
    wx.switchTab({ url: '/pages/coupons/coupons' })
  },
  goCouponUsage() {
    wx.setStorageSync('user_coupons_tab', 2)
    wx.switchTab({ url: '/pages/coupons/coupons' })
  },
  goReviews() {
    wx.navigateTo({ url: '/pages/reviews/reviews' })
  },
  goReviewsDone() {
    wx.navigateTo({ url: '/pages/reviews/reviews?tab=1' })
  },
  goRefunds() {
    wx.navigateTo({ url: '/pages/refunds/refunds' })
  },
  goFaq() {
    wx.navigateTo({ url: '/pages/faq/faq' })
  },
  goSettings() {
    wx.navigateTo({ url: '/pages/settings/settings' })
  },
  goMessageSettings() {
    wx.navigateTo({ url: '/pages/message-settings/message-settings' })
  },
  goPrivacySettings() {
    wx.navigateTo({ url: '/pages/privacy-settings/privacy-settings' })
  },
  logout() {
    wx.showModal({
      title: '退出登录',
      content: '确定退出当前账号？',
      success: (r) => {
        if (r.confirm) {
          wx.removeStorageSync('user_token')
          wx.reLaunch({ url: '/pages/login/login' })
        }
      }
    })
  }
})
